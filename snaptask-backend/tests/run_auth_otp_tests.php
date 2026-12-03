<?php
declare(strict_types=1);

/**
 * Executable End-to-End Backend Verification Script for PHP 8.0+
 * Tests registration email OTP, login enforcement, forgot password OTP (5-min expiry,
 * single-use, attempt limits), password reset, and settings change password against MySQL.
 */

$rootDir = dirname(__DIR__);
require_once $rootDir . '/vendor/autoload.php';

// Load .env
$envFile = $rootDir . '/.env';
if (file_exists($envFile)) {
    foreach (file($envFile, FILE_IGNORE_NEW_LINES | FILE_SKIP_EMPTY_LINES) as $line) {
        $line = trim($line);
        if ($line === '' || str_starts_with($line, '#') || !str_contains($line, '=')) {
            continue;
        }
        [$k, $v] = explode('=', $line, 2);
        putenv(trim($k) . '=' . trim($v, " \t\n\r\0\x0B\"'"));
    }
}

use App\Core\Database;
use App\Exceptions\MailDeliveryException;
use App\Helpers\EmailValidationHelper;
use App\Repositories\OtpRepository;
use App\Repositories\SettingsRepository;
use App\Repositories\UserRepository;
use App\Services\AuthService;
use App\Services\MailService;
use App\Services\MailServiceInterface;

class SpyMailService implements MailServiceInterface
{
    public array $sent = [];
    public ?string $lastRegistrationOtp = null;
    public ?string $lastResetOtp = null;

    public function sendRegistrationOtpEmail(string $toEmail, string $userName, string $otp, int $expiryMinutes): void
    {
        $this->lastRegistrationOtp = $otp;
        $this->sent[] = ['type' => 'registration_otp', 'to' => $toEmail, 'otp' => $otp, 'expiry' => $expiryMinutes];
    }

    public function sendEmailVerifiedNotification(string $toEmail, string $userName): void
    {
        $this->sent[] = ['type' => 'email_verified', 'to' => $toEmail];
    }

    public function sendPasswordResetOtpEmail(string $toEmail, string $userName, string $otp, int $expiryMinutes): void
    {
        $this->lastResetOtp = $otp;
        $this->sent[] = ['type' => 'reset_otp', 'to' => $toEmail, 'otp' => $otp, 'expiry' => $expiryMinutes];
    }

    public function sendPasswordResetConfirmationEmail(string $toEmail, string $userName): void
    {
        $this->sent[] = ['type' => 'reset_confirmation', 'to' => $toEmail];
    }

    public function sendPasswordChangedNotificationEmail(string $toEmail, string $userName): void
    {
        $this->sent[] = ['type' => 'password_changed', 'to' => $toEmail];
    }
}

function assertTrueCustom(bool $cond, string $message): void
{
    if (!$cond) {
        fwrite(STDERR, "[FAIL] {$message}\n");
        exit(1);
    }
    echo "[PASS] {$message}\n";
}

$pdo = Database::getConnection();
$testEmail = 'otp.verify.test.' . time() . '@gmail.com';
$spyMailer = new SpyMailService();
$userRepo = new UserRepository($pdo);
$otpRepo = new OtpRepository($pdo);
$authService = new AuthService($userRepo, new SettingsRepository(), $otpRepo, $spyMailer);

try {
    // 1. Format & domain checks
    assertTrueCustom(!EmailValidationHelper::isValidFormat('invalid-email'), 'Rejects invalid email syntax');
    assertTrueCustom(!EmailValidationHelper::hasResolvableDomain('nobody@nonexistent-domain-xyz-99999.com'), 'Rejects unresolvable domain');

    // 2. Register sends hashed OTP & does NOT verify user yet
    $reg = $authService->register('Test User', $testEmail, 'InitialPass123!');
    assertTrueCustom($reg['requires_verification'] === true, 'Register requires email OTP verification');
    assertTrueCustom($reg['user']['email_verified_at'] === null, 'Newly registered user starts unverified');
    assertTrueCustom(preg_match('/^\d{6}$/', (string)$spyMailer->lastRegistrationOtp) === 1, '6-digit registration OTP generated');

    // Verify DB stores hash, NOT plaintext OTP
    $otpRow = $otpRepo->findLatestActiveOtp($testEmail, 'email_verification');
    assertTrueCustom($otpRow !== null && $otpRow->otp_hash !== $spyMailer->lastRegistrationOtp, 'DB stores hashed OTP only');
    assertTrueCustom(password_verify((string)$spyMailer->lastRegistrationOtp, $otpRow->otp_hash), 'Stored OTP hash verifies against issued OTP');

    // 3. Login blocked before email verification
    $blockedLogin = false;
    try {
        $authService->login($testEmail, 'InitialPass123!');
    } catch (\DomainException $e) {
        $blockedLogin = true;
    }
    assertTrueCustom($blockedLogin, 'Login blocked prior to email OTP verification');

    // 4. Wrong OTP increments attempts
    $wrongFailed = false;
    try {
        $authService->verifyRegistrationEmail($testEmail, '000000');
    } catch (\InvalidArgumentException $e) {
        $wrongFailed = str_contains($e->getMessage(), 'attempt(s) remaining');
    }
    assertTrueCustom($wrongFailed, 'Wrong registration OTP increments attempts and reports remaining');

    // 5. Valid registration OTP verifies user, issues tokens, sends confirmation email, and is single-use
    $verified = $authService->verifyRegistrationEmail($testEmail, (string)$spyMailer->lastRegistrationOtp);
    assertTrueCustom(!empty($verified['access_token']) && $verified['user']['email_verified_at'] !== null, 'Valid OTP verifies account and issues JWT tokens');
    assertTrueCustom(end($spyMailer->sent)['type'] === 'email_verified', 'Sends email verified notification');

    $reuseFailed = false;
    try {
        $authService->verifyRegistrationEmail($testEmail, (string)$spyMailer->lastRegistrationOtp);
    } catch (\InvalidArgumentException $e) {
        $reuseFailed = true;
    }
    assertTrueCustom($reuseFailed, 'Registration OTP cannot be reused after confirmation');

    // 6. Forgot Password rejects unregistered email
    $notFoundRejected = false;
    try {
        $authService->requestPasswordReset('unregistered.' . time() . '@gmail.com');
    } catch (\OutOfBoundsException $e) {
        $notFoundRejected = true;
    }
    assertTrueCustom($notFoundRejected, 'Forgot password rejects unregistered email');

    // 7. Forgot Password issues 6-digit OTP (5-min expiry) for registered email
    $fpRes = $authService->requestPasswordReset($testEmail);
    assertTrueCustom($fpRes['expires_in_seconds'] === 300, 'Password reset OTP expiry is 5 minutes (300s)');
    $resetOtp = (string)$spyMailer->lastResetOtp;
    assertTrueCustom(preg_match('/^\d{6}$/', $resetOtp) === 1, '6-digit password reset OTP generated');

    // 8. Verify reset OTP -> returns reset_token and consumes OTP
    $verifyReset = $authService->verifyPasswordResetOtp($testEmail, $resetOtp);
    assertTrueCustom(!empty($verifyReset['reset_token']), 'Valid reset OTP returns reset_token');

    $otpReuseBlocked = false;
    try {
        $authService->verifyPasswordResetOtp($testEmail, $resetOtp);
    } catch (\RuntimeException $e) {
        $otpReuseBlocked = true;
    }
    assertTrueCustom($otpReuseBlocked, 'Forgot password OTP is single-use');

    // 9. Reset password validates match & updates hash, revokes sessions, sends notification
    $authService->resetPasswordWithToken($testEmail, $verifyReset['reset_token'], 'ResetPass456!', 'ResetPass456!');
    assertTrueCustom(end($spyMailer->sent)['type'] === 'reset_confirmation', 'Sends password reset confirmation email');

    $oldLoginFailed = false;
    try {
        $authService->login($testEmail, 'InitialPass123!');
    } catch (\InvalidArgumentException $e) {
        $oldLoginFailed = true;
    }
    assertTrueCustom($oldLoginFailed, 'Old password no longer works after reset');

    $newLogin = $authService->login($testEmail, 'ResetPass456!');
    assertTrueCustom(!empty($newLogin['access_token']), 'Login succeeds with newly reset password');

    // 10. Settings Change Password verifies current password, updates hash, sends notification
    $userId = (int)$newLogin['user']['id'];
    $wrongCurrentBlocked = false;
    try {
        $authService->changePassword($userId, 'WrongCurrent!', 'ChangedPass789!', 'ChangedPass789!');
    } catch (\InvalidArgumentException $e) {
        $wrongCurrentBlocked = true;
    }
    assertTrueCustom($wrongCurrentBlocked, 'Change password rejects incorrect current password');

    $authService->changePassword($userId, 'ResetPass456!', 'ChangedPass789!', 'ChangedPass789!');
    assertTrueCustom(end($spyMailer->sent)['type'] === 'password_changed', 'Sends password change notification email');
    $finalLogin = $authService->login($testEmail, 'ChangedPass789!');
    assertTrueCustom(!empty($finalLogin['access_token']), 'Login succeeds with changed password');

    // 11. Attempt limit lockout test on fresh reset OTP
    $pdo->prepare("UPDATE auth_otps SET created_at = DATE_SUB(NOW(), INTERVAL 60 SECOND) WHERE email = ?")->execute([$testEmail]);
    $authService->requestPasswordReset($testEmail);
    for ($i = 1; $i <= 5; $i++) {
        try {
            $authService->verifyPasswordResetOtp($testEmail, '000001');
        } catch (\Throwable $e) {
            if ($i === 5) {
                assertTrueCustom(str_contains($e->getMessage(), 'Maximum attempts reached'), '5 failed OTP attempts locks and invalidates OTP');
            }
        }
    }

    // 12. Expiry enforcement test
    $pdo->prepare("UPDATE auth_otps SET created_at = DATE_SUB(NOW(), INTERVAL 60 SECOND) WHERE email = ?")->execute([$testEmail]);
    $authService->requestPasswordReset($testEmail);
    $freshOtp = (string)$spyMailer->lastResetOtp;
    $pdo->prepare("UPDATE auth_otps SET expires_at = DATE_SUB(NOW(), INTERVAL 10 SECOND) WHERE email = ? AND used_at IS NULL")->execute([$testEmail]);
    $expiredBlocked = false;
    try {
        $authService->verifyPasswordResetOtp($testEmail, $freshOtp);
    } catch (\RuntimeException $e) {
        $expiredBlocked = str_contains($e->getMessage(), 'expired');
    }
    assertTrueCustom($expiredBlocked, 'Expired OTP is rejected after 5-minute window');

    // 13. Real MailService throws honest SMTP_NOT_CONFIGURED when SMTP credentials are empty
    putenv('SMTP_PASSWORD=');
    putenv('MAIL_HTTPS_RELAY_URL=');
    $_ENV['SMTP_PASSWORD'] = '';
    $_ENV['MAIL_HTTPS_RELAY_URL'] = '';

    $realMailer = new MailService();
    $smtpCheckThrew = false;
    try {
        $realMailer->sendPasswordResetConfirmationEmail($testEmail, 'Test User');
    } catch (MailDeliveryException $e) {
        $smtpCheckThrew = $e->getErrorCode() === 'SMTP_NOT_CONFIGURED' && str_contains($e->getMessage(), 'not configured');
    }
    assertTrueCustom($smtpCheckThrew, 'Real PHPMailer MailService throws SMTP_NOT_CONFIGURED when credentials are blank');

    // 14. Real MailService distinguishes network/firewall error when unreachable host/port configured in memory
    putenv('MAIL_TRANSPORT=smtp');
    putenv('SMTP_HOST=127.0.0.1');
    putenv('SMTP_PORT=59999');
    putenv('SMTP_ENCRYPTION=none');
    putenv('SMTP_USERNAME=test@example.com');
    putenv('SMTP_PASSWORD=dummy-test-only');
    putenv('MAIL_FROM_ADDRESS=test@example.com');
    $_ENV['MAIL_TRANSPORT'] = 'smtp';
    $_ENV['SMTP_HOST'] = '127.0.0.1';
    $_ENV['SMTP_PORT'] = '59999';
    $_ENV['SMTP_ENCRYPTION'] = 'none';
    $_ENV['SMTP_USERNAME'] = 'test@example.com';
    $_ENV['SMTP_PASSWORD'] = 'dummy-test-only';
    $_ENV['MAIL_FROM_ADDRESS'] = 'test@example.com';

    $networkThrew = false;
    try {
        $realMailer->sendPasswordChangedNotificationEmail($testEmail, 'Test User');
    } catch (MailDeliveryException $e) {
        $networkThrew = $e->getErrorCode() === 'SMTP_NETWORK_ERROR';
    }
    assertTrueCustom($networkThrew, 'Real MailService distinguishes SMTP_NETWORK_ERROR on closed/blocked port');

    // 15. MAIL_TRANSPORT=auto uses HTTPS relay fallback cleanly if SMTP port is blocked and relay rejects invalid endpoint
    putenv('MAIL_TRANSPORT=auto');
    putenv('MAIL_HTTPS_RELAY_URL=http://127.0.0.1:59998/exec');
    $_ENV['MAIL_TRANSPORT'] = 'auto';
    $_ENV['MAIL_HTTPS_RELAY_URL'] = 'http://127.0.0.1:59998/exec';

    $relayAttempted = false;
    try {
        $realMailer->sendPasswordChangedNotificationEmail($testEmail, 'Test User');
    } catch (MailDeliveryException $e) {
        $relayAttempted = str_contains($e->getMessage(), 'HTTPS mail relay');
    }
    assertTrueCustom($relayAttempted, 'MAIL_TRANSPORT=auto cleanly falls back to HTTPS mail relay when SMTP is blocked');

    echo "\nALL 17 BACKEND OTP & PASSWORD SECURITY CHECKS PASSED!\n";
} finally {
    // Cleanup synthetic test user & cascade rows
    $pdo->prepare('DELETE FROM users WHERE email = ?')->execute([$testEmail]);
}
