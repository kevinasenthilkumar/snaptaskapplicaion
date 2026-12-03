<?php
declare(strict_types=1);

namespace App\Repositories;

use App\Core\Database;
use PDO;

class OtpRepository
{
    private PDO $pdo;

    public function __construct(?PDO $pdo = null)
    {
        $this->pdo = $pdo ?? Database::getConnection();
    }

    public function invalidateActiveOtps(string $email, string $purpose): void
    {
        $stmt = $this->pdo->prepare(
            'UPDATE auth_otps SET used_at = NOW() WHERE email = ? AND purpose = ? AND used_at IS NULL'
        );
        $stmt->execute([strtolower(trim($email)), $purpose]);
    }

    public function createOtp(
        ?int $userId,
        string $email,
        string $purpose,
        string $otpHash,
        int $ttlSeconds = 300,
        int $maxAttempts = 5,
        ?string $ipAddress = null
    ): int {
        $stmt = $this->pdo->prepare(
            'INSERT INTO auth_otps (user_id, email, purpose, otp_hash, attempts, max_attempts, expires_at, ip_address)
             VALUES (?, ?, ?, ?, 0, ?, DATE_ADD(NOW(), INTERVAL ? SECOND), ?)'
        );
        $stmt->execute([
            $userId,
            strtolower(trim($email)),
            $purpose,
            $otpHash,
            $maxAttempts,
            $ttlSeconds,
            $ipAddress,
        ]);

        return (int)$this->pdo->lastInsertId();
    }

    public function findLatestActiveOtp(string $email, string $purpose): ?object
    {
        $stmt = $this->pdo->prepare(
            'SELECT *, (expires_at <= NOW()) AS is_expired,
                    (reset_expires_at IS NOT NULL AND reset_expires_at <= NOW()) AS is_reset_expired
             FROM auth_otps
             WHERE email = ? AND purpose = ? AND used_at IS NULL
             ORDER BY id DESC
             LIMIT 1'
        );
        $stmt->execute([strtolower(trim($email)), $purpose]);
        $row = $stmt->fetch(PDO::FETCH_OBJ);
        return $row ?: null;
    }

    public function incrementAttempts(int $otpId): int
    {
        $stmt = $this->pdo->prepare('UPDATE auth_otps SET attempts = attempts + 1 WHERE id = ?');
        $stmt->execute([$otpId]);

        $sel = $this->pdo->prepare('SELECT attempts FROM auth_otps WHERE id = ? LIMIT 1');
        $sel->execute([$otpId]);
        return (int)$sel->fetchColumn();
    }

    public function markOtpVerifiedWithResetToken(int $otpId, string $resetTokenHash, int $resetTtlSeconds = 600): void
    {
        $stmt = $this->pdo->prepare(
            'UPDATE auth_otps
             SET verified_at = NOW(),
                 reset_token_hash = ?,
                 reset_expires_at = DATE_ADD(NOW(), INTERVAL ? SECOND)
             WHERE id = ?'
        );
        $stmt->execute([$resetTokenHash, $resetTtlSeconds, $otpId]);
    }

    public function markUsed(int $otpId): void
    {
        $stmt = $this->pdo->prepare('UPDATE auth_otps SET used_at = NOW() WHERE id = ?');
        $stmt->execute([$otpId]);
    }

    public function secondsSinceLastRequest(string $email, string $purpose): ?int
    {
        $stmt = $this->pdo->prepare(
            'SELECT TIMESTAMPDIFF(SECOND, created_at, NOW()) AS elapsed
             FROM auth_otps
             WHERE email = ? AND purpose = ?
             ORDER BY id DESC
             LIMIT 1'
        );
        $stmt->execute([strtolower(trim($email)), $purpose]);
        $val = $stmt->fetchColumn();
        return $val === false ? null : (int)$val;
    }
}
