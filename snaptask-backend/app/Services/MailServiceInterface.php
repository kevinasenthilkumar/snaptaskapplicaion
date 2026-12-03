<?php
declare(strict_types=1);

namespace App\Services;

interface MailServiceInterface
{
    public function sendRegistrationOtpEmail(string $toEmail, string $userName, string $otp, int $expiryMinutes): void;

    public function sendEmailVerifiedNotification(string $toEmail, string $userName): void;

    public function sendPasswordResetOtpEmail(string $toEmail, string $userName, string $otp, int $expiryMinutes): void;

    public function sendPasswordResetConfirmationEmail(string $toEmail, string $userName): void;

    public function sendPasswordChangedNotificationEmail(string $toEmail, string $userName): void;
}
