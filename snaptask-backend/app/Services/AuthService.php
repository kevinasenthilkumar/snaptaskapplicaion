<?php
declare(strict_types=1);

namespace App\Services;

use App\Config\Mail;
use App\Core\Database;
use App\Core\Jwt;
use App\Core\Logger;
use App\Helpers\EmailValidationHelper;
use App\Models\User;
use App\Repositories\OtpRepository;
use App\Repositories\SettingsRepository;
use App\Repositories\UserRepository;

class AuthService
{
    private UserRepository $userRepo;
    private SettingsRepository $settingsRepo;
    private OtpRepository $otpRepo;
    private MailServiceInterface $mailService;

    public function __construct(
        ?UserRepository $userRepo = null,
        ?SettingsRepository $settingsRepo = null,
        ?OtpRepository $otpRepo = null,
        ?MailServiceInterface $mailService = null
    ) {
        $this->userRepo = $userRepo ?? new UserRepository();
        $this->settingsRepo = $settingsRepo ?? new SettingsRepository();
        $this->otpRepo = $otpRepo ?? new OtpRepository();
        $this->mailService = $mailService ?? new MailService();
    }

    /**
     * Step 1 of Account Creation:
     * Validate format & domain, store unverified user, generate single-use 6-digit OTP
     * (hashed in DB, 5-min expiry), and dispatch via PHPMailer SMTP.
     */
    public function register(string $name, string $email, string $password, ?string $ip = null, bool $checkDns = true): array
    {
        $normalizedEmail = strtolower(trim($email));
        $trimmedName = trim($name);

        if (!EmailValidationHelper::isValidFormat($normalizedEmail)) {
            throw new \InvalidArgumentException('Please enter a valid email address.', 422);
        }

        if ($checkDns && !EmailValidationHelper::hasResolvableDomain($normalizedEmail)) {
            throw new \InvalidArgumentException('This email domain does not appear to accept emails. Please enter a real email address.', 422);
        }

        $existing = $this->userRepo->findByEmail($normalizedEmail);
        if ($existing && $existing->email_verified_at !== null) {
            throw new \InvalidArgumentException('A user with this email address already exists.', 409);
        }

        $passwordHash = password_hash($password, PASSWORD_BCRYPT);
        $otp = $this->generateSixDigitOtp();
        $otpHash = password_hash($otp, PASSWORD_BCRYPT);
        $ttl = Mail::otpExpirySeconds();
        $maxAttempts = Mail::otpMaxAttempts();
        $expiryMinutes = (int)ceil($ttl / 60);

        $user = Database::transaction(function () use (
            $existing,
            $trimmedName,
            $normalizedEmail,
            $passwordHash,
            $otpHash,
            $otp,
            $ttl,
            $maxAttempts,
            $expiryMinutes,
            $ip
        ): User {
            if ($existing) {
                $targetUser = $this->userRepo->updateUnverifiedRegistration($existing->id, $trimmedName, $passwordHash);
            } else {
                $targetUser = $this->userRepo->create([
                    'name' => $trimmedName,
                    'email' => $normalizedEmail,
                    'password_hash' => $passwordHash,
                    'status' => 'active',
                    'email_verified_at' => null,
                ]);
            }

            $this->otpRepo->invalidateActiveOtps($normalizedEmail, 'email_verification');
            $this->otpRepo->createOtp(
                $targetUser->id,
                $normalizedEmail,
                'email_verification',
                $otpHash,
                $ttl,
                $maxAttempts,
                $ip
            );

            // Must succeed for registration OTP to be considered sent; otherwise transaction rolls back
            $this->mailService->sendRegistrationOtpEmail($normalizedEmail, $targetUser->name, $otp, $expiryMinutes);

            return $targetUser;
        });

        return [
            'requires_verification' => true,
            'email' => $user->email,
            'expires_in_seconds' => $ttl,
            'user' => $user->toArray(),
        ];
    }

    /**
     * Step 2 of Account Creation:
     * Verify registration email OTP, mark account verified, send confirmation email, and issue tokens.
     */
    public function verifyRegistrationEmail(
        string $email,
        string $otp,
        ?string $deviceName = null,
        ?string $ip = null,
        ?string $userAgent = null
    ): array {
        $normalizedEmail = strtolower(trim($email));
        $trimmedOtp = trim($otp);

        if (!preg_match('/^\d{6}$/', $trimmedOtp)) {
            throw new \InvalidArgumentException('Please enter a valid 6-digit verification code.');
        }

        $user = $this->userRepo->findByEmail($normalizedEmail);
        if (!$user) {
            throw new \OutOfBoundsException('No registration found for this email address.');
        }

        if ($user->email_verified_at !== null) {
            throw new \InvalidArgumentException('This email address is already verified. Please sign in.');
        }

        $otpRecord = $this->otpRepo->findLatestActiveOtp($normalizedEmail, 'email_verification');
        if (!$otpRecord) {
            throw new \RuntimeException('No active verification OTP found. Please request a new code.');
        }

        if ((int)$otpRecord->is_expired === 1) {
            $this->otpRepo->markUsed((int)$otpRecord->id);
            throw new \RuntimeException('Verification code has expired. Please request a new OTP.');
        }

        if ((int)$otpRecord->attempts >= (int)$otpRecord->max_attempts) {
            $this->otpRepo->markUsed((int)$otpRecord->id);
            throw new \RuntimeException('Maximum verification attempts exceeded. Please request a new OTP.');
        }

        if (!password_verify($trimmedOtp, (string)$otpRecord->otp_hash)) {
            $newAttempts = $this->otpRepo->incrementAttempts((int)$otpRecord->id);
            $remaining = max(0, (int)$otpRecord->max_attempts - $newAttempts);
            if ($remaining === 0) {
                $this->otpRepo->markUsed((int)$otpRecord->id);
                throw new \InvalidArgumentException('Invalid OTP. Maximum attempts reached. Please request a new code.');
            }
            throw new \InvalidArgumentException("Invalid verification code. {$remaining} attempt(s) remaining.");
        }

        $verifiedUser = Database::transaction(function () use ($otpRecord, $user): User {
            $this->otpRepo->markUsed((int)$otpRecord->id);
            $this->userRepo->markEmailVerified($user->id);

            // Initialize default user settings and automation settings upon verified activation
            $this->settingsRepo->getSettings($user->id);
            $this->settingsRepo->getAutomation($user->id);

            return $this->userRepo->findById($user->id);
        });

        try {
            $this->mailService->sendEmailVerifiedNotification($verifiedUser->email, $verifiedUser->name);
        } catch (\Throwable $e) {
            Logger::warning('Email verification confirmed, but confirmation email failed: ' . $e->getMessage(), [
                'email' => $verifiedUser->email,
            ]);
        }

        $tokens = $this->generateTokens($verifiedUser, $deviceName, $ip, $userAgent);

        return [
            'user' => $verifiedUser->toArray(),
            'access_token' => $tokens['access_token'],
            'refresh_token' => $tokens['refresh_token'],
            'token_type' => 'Bearer',
            'expires_in' => $tokens['expires_in'],
        ];
    }

    public function resendRegistrationOtp(string $email, ?string $ip = null): array
    {
        $normalizedEmail = strtolower(trim($email));
        $user = $this->userRepo->findByEmail($normalizedEmail);

        if (!$user) {
            throw new \OutOfBoundsException('No registration found for this email address.');
        }

        if ($user->email_verified_at !== null) {
            throw new \InvalidArgumentException('This email address is already verified. Please sign in.');
        }

        $elapsed = $this->otpRepo->secondsSinceLastRequest($normalizedEmail, 'email_verification');
        if ($elapsed !== null && $elapsed < 30) {
            $wait = 30 - $elapsed;
            throw new \OverflowException("Please wait {$wait} seconds before requesting another verification code.");
        }

        $otp = $this->generateSixDigitOtp();
        $otpHash = password_hash($otp, PASSWORD_BCRYPT);
        $ttl = Mail::otpExpirySeconds();
        $maxAttempts = Mail::otpMaxAttempts();
        $expiryMinutes = (int)ceil($ttl / 60);

        Database::transaction(function () use ($user, $normalizedEmail, $otpHash, $otp, $ttl, $maxAttempts, $expiryMinutes, $ip): void {
            $this->otpRepo->invalidateActiveOtps($normalizedEmail, 'email_verification');
            $this->otpRepo->createOtp($user->id, $normalizedEmail, 'email_verification', $otpHash, $ttl, $maxAttempts, $ip);
            $this->mailService->sendRegistrationOtpEmail($normalizedEmail, $user->name, $otp, $expiryMinutes);
        });

        return [
            'email' => $user->email,
            'expires_in_seconds' => $ttl,
        ];
    }

    public function login(string $email, string $password, ?string $deviceName = null, ?string $ip = null, ?string $userAgent = null): array
    {
        $user = $this->userRepo->findByEmail($email);
        if (!$user) {
            throw new \InvalidArgumentException('Invalid email or password.');
        }

        if (!password_verify($password, $user->password_hash)) {
            throw new \InvalidArgumentException('Invalid email or password.');
        }

        if ($user->status !== 'active') {
            throw new \RuntimeException('Account is currently ' . $user->status);
        }

        if ($user->email_verified_at === null) {
            throw new \DomainException('Your email address is not verified yet. Please confirm the verification OTP sent to your email.');
        }

        $tokens = $this->generateTokens($user, $deviceName, $ip, $userAgent);

        return [
            'user' => $user->toArray(),
            'access_token' => $tokens['access_token'],
            'refresh_token' => $tokens['refresh_token'],
            'token_type' => 'Bearer',
            'expires_in' => $tokens['expires_in'],
        ];
    }

    /**
     * Forgot Password Step 1:
     * Verify registered email exists in MySQL users table, generate 6-digit OTP
     * (5-min expiry, hashed in DB, single-use), and send via PHPMailer SMTP.
     */
    public function requestPasswordReset(string $email, ?string $ip = null): array
    {
        $normalizedEmail = strtolower(trim($email));
        if (!EmailValidationHelper::isValidFormat($normalizedEmail)) {
            throw new \InvalidArgumentException('Please enter a valid email address.');
        }

        $user = $this->userRepo->findByEmail($normalizedEmail);
        if (!$user) {
            throw new \OutOfBoundsException('No SnapTask account found with this email address.');
        }

        if ($user->status !== 'active') {
            throw new \RuntimeException('Account is currently ' . $user->status);
        }

        $elapsed = $this->otpRepo->secondsSinceLastRequest($normalizedEmail, 'password_reset');
        if ($elapsed !== null && $elapsed < 30) {
            $wait = 30 - $elapsed;
            throw new \OverflowException("Please wait {$wait} seconds before requesting another OTP.");
        }

        $otp = $this->generateSixDigitOtp();
        $otpHash = password_hash($otp, PASSWORD_BCRYPT);
        $ttl = Mail::otpExpirySeconds();
        $maxAttempts = Mail::otpMaxAttempts();
        $expiryMinutes = (int)ceil($ttl / 60);

        Database::transaction(function () use ($user, $normalizedEmail, $otpHash, $otp, $ttl, $maxAttempts, $expiryMinutes, $ip): void {
            $this->otpRepo->invalidateActiveOtps($normalizedEmail, 'password_reset');
            $this->otpRepo->createOtp(
                $user->id,
                $normalizedEmail,
                'password_reset',
                $otpHash,
                $ttl,
                $maxAttempts,
                $ip
            );
            $this->mailService->sendPasswordResetOtpEmail($normalizedEmail, $user->name, $otp, $expiryMinutes);
        });

        return [
            'email' => $user->email,
            'expires_in_seconds' => $ttl,
        ];
    }

    /**
     * Forgot Password Step 2:
     * Verify 6-digit OTP (checks expiry, attempts limit, single-use), and issue short-lived reset token.
     */
    public function verifyPasswordResetOtp(string $email, string $otp): array
    {
        $normalizedEmail = strtolower(trim($email));
        $trimmedOtp = trim($otp);

        if (!preg_match('/^\d{6}$/', $trimmedOtp)) {
            throw new \InvalidArgumentException('Please enter a valid 6-digit verification code.');
        }

        $user = $this->userRepo->findByEmail($normalizedEmail);
        if (!$user) {
            throw new \OutOfBoundsException('No SnapTask account found with this email address.');
        }

        $otpRecord = $this->otpRepo->findLatestActiveOtp($normalizedEmail, 'password_reset');
        if (!$otpRecord) {
            throw new \RuntimeException('No active password reset OTP found. Please request a new code.');
        }

        // Single-use OTP protection: once verified, the 6-digit OTP cannot be reused
        if ($otpRecord->verified_at !== null) {
            throw new \RuntimeException('This OTP has already been used. Please request a new code if needed.');
        }

        if ((int)$otpRecord->is_expired === 1) {
            $this->otpRepo->markUsed((int)$otpRecord->id);
            throw new \RuntimeException('Verification code has expired. Please request a new OTP.');
        }

        if ((int)$otpRecord->attempts >= (int)$otpRecord->max_attempts) {
            $this->otpRepo->markUsed((int)$otpRecord->id);
            throw new \RuntimeException('Maximum verification attempts exceeded. Please request a new OTP.');
        }

        if (!password_verify($trimmedOtp, (string)$otpRecord->otp_hash)) {
            $newAttempts = $this->otpRepo->incrementAttempts((int)$otpRecord->id);
            $remaining = max(0, (int)$otpRecord->max_attempts - $newAttempts);
            if ($remaining === 0) {
                $this->otpRepo->markUsed((int)$otpRecord->id);
                throw new \InvalidArgumentException('Invalid OTP. Maximum attempts reached. Please request a new code.');
            }
            throw new \InvalidArgumentException("Invalid OTP. {$remaining} attempt(s) remaining.");
        }

        $resetToken = bin2hex(random_bytes(32));
        $resetTokenHash = password_hash($resetToken, PASSWORD_BCRYPT);
        $resetTtl = Mail::resetTokenExpirySeconds();

        $this->otpRepo->markOtpVerifiedWithResetToken((int)$otpRecord->id, $resetTokenHash, $resetTtl);

        return [
            'email' => $user->email,
            'reset_token' => $resetToken,
        ];
    }

    /**
     * Forgot Password Step 3:
     * Validate reset_token & password confirmation, update password_hash() securely,
     * consume token (single-use), revoke active sessions, and send confirmation email.
     */
    public function resetPasswordWithToken(
        string $email,
        string $resetToken,
        string $newPassword,
        string $confirmPassword
    ): bool {
        $normalizedEmail = strtolower(trim($email));

        if ($newPassword !== $confirmPassword) {
            throw new \InvalidArgumentException('New password and confirmation password do not match.');
        }

        if (mb_strlen($newPassword) < 8) {
            throw new \InvalidArgumentException('Password must be at least 8 characters long.');
        }

        $user = $this->userRepo->findByEmail($normalizedEmail);
        if (!$user) {
            throw new \OutOfBoundsException('No SnapTask account found with this email address.');
        }

        $otpRecord = $this->otpRepo->findLatestActiveOtp($normalizedEmail, 'password_reset');
        if (!$otpRecord || $otpRecord->verified_at === null || empty($otpRecord->reset_token_hash)) {
            throw new \RuntimeException('OTP verification is required before resetting your password.');
        }

        if ((int)$otpRecord->is_reset_expired === 1) {
            $this->otpRepo->markUsed((int)$otpRecord->id);
            throw new \RuntimeException('Password reset session expired. Please request a new OTP.');
        }

        if (!password_verify($resetToken, (string)$otpRecord->reset_token_hash)) {
            throw new \RuntimeException('Invalid password reset session. Please restart the reset process.');
        }

        $newHash = password_hash($newPassword, PASSWORD_BCRYPT);

        Database::transaction(function () use ($user, $otpRecord, $newHash): void {
            $this->userRepo->updatePassword($user->id, $newHash);
            $this->userRepo->markEmailVerified($user->id);
            $this->otpRepo->markUsed((int)$otpRecord->id);
            $this->userRepo->deleteAllSessions($user->id);
        });

        try {
            $this->mailService->sendPasswordResetConfirmationEmail($user->email, $user->name);
        } catch (\Throwable $e) {
            Logger::warning('Password reset succeeded, but confirmation email failed: ' . $e->getMessage(), [
                'email' => $user->email,
            ]);
        }

        return true;
    }

    public function refresh(string $refreshToken, ?string $ip = null, ?string $userAgent = null): array
    {
        $payload = Jwt::decode($refreshToken);
        if (!$payload || !isset($payload['sub'], $payload['jti'], $payload['type']) || $payload['type'] !== 'refresh') {
            throw new \InvalidArgumentException('Invalid or expired refresh token.');
        }

        $tokenId = $payload['jti'];
        $session = $this->userRepo->findSessionByTokenId($tokenId);
        if (!$session) {
            throw new \InvalidArgumentException('Refresh token session revoked or expired.');
        }

        $userId = (int)$payload['sub'];
        $user = $this->userRepo->findById($userId);
        if (!$user || $user->status !== 'active' || $user->email_verified_at === null) {
            throw new \InvalidArgumentException('User account invalid, unverified, or suspended.');
        }

        // Delete old session (Refresh Token Rotation)
        $this->userRepo->deleteSessionByTokenId($tokenId);

        // Generate fresh token pair
        $tokens = $this->generateTokens($user, $session->device_name, $ip, $userAgent);

        return [
            'access_token' => $tokens['access_token'],
            'refresh_token' => $tokens['refresh_token'],
            'expires_in' => $tokens['expires_in'],
        ];
    }

    public function logout(int $userId): bool
    {
        return $this->userRepo->deleteAllSessions($userId);
    }

    public function updateProfile(int $userId, array $data): User
    {
        $this->userRepo->updateProfile($userId, $data);
        return $this->userRepo->findById($userId);
    }

    public function changePassword(
        int $userId,
        string $currentPassword,
        string $newPassword,
        ?string $confirmPassword = null
    ): bool {
        $user = $this->userRepo->findById($userId);
        if (!$user || !password_verify($currentPassword, $user->password_hash)) {
            throw new \InvalidArgumentException('Current password does not match our records.');
        }

        if ($confirmPassword !== null && $newPassword !== $confirmPassword) {
            throw new \InvalidArgumentException('New password and confirmation password do not match.');
        }

        if (password_verify($newPassword, $user->password_hash)) {
            throw new \InvalidArgumentException('New password must be different from your current password.');
        }

        $newHash = password_hash($newPassword, PASSWORD_BCRYPT);
        $updated = $this->userRepo->updatePassword($userId, $newHash);

        if ($updated) {
            try {
                $this->mailService->sendPasswordChangedNotificationEmail($user->email, $user->name);
            } catch (\Throwable $e) {
                Logger::warning('Password changed in DB, but security notification email failed: ' . $e->getMessage(), [
                    'email' => $user->email,
                ]);
            }
        }

        return $updated;
    }

    private function generateSixDigitOtp(): string
    {
        return (string)random_int(100000, 999999);
    }

    private function generateTokens(User $user, ?string $deviceName = null, ?string $ip = null, ?string $userAgent = null): array
    {
        $accessExpiry = (int)(getenv('JWT_ACCESS_EXPIRY') ?: 3600); // 1 hour
        $refreshExpiry = (int)(getenv('JWT_REFRESH_EXPIRY') ?: 2592000); // 30 days

        $now = time();
        $tokenId = bin2hex(random_bytes(16));

        // Access Token
        $accessPayload = [
            'sub' => $user->id,
            'email' => $user->email,
            'name' => $user->name,
            'type' => 'access',
            'iat' => $now,
            'exp' => $now + $accessExpiry,
        ];
        $accessToken = Jwt::encode($accessPayload, null, $accessExpiry);

        // Refresh Token
        $refreshPayload = [
            'sub' => $user->id,
            'jti' => $tokenId,
            'type' => 'refresh',
            'iat' => $now,
            'exp' => $now + $refreshExpiry,
        ];
        $refreshToken = Jwt::encode($refreshPayload, null, $refreshExpiry);

        // Track session in DB
        $tokenHash = hash('sha256', $refreshToken);
        $this->userRepo->createSession($user->id, $tokenId, $tokenHash, $deviceName, $ip, $userAgent, $refreshExpiry);

        return [
            'access_token' => $accessToken,
            'refresh_token' => $refreshToken,
            'expires_in' => $accessExpiry,
        ];
    }
}
