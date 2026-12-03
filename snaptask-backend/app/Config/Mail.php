<?php
declare(strict_types=1);

namespace App\Config;

class Mail
{
    public static function host(): string
    {
        return trim((string)(getenv('SMTP_HOST') ?: 'smtp.gmail.com'));
    }

    public static function port(): int
    {
        return (int)(getenv('SMTP_PORT') ?: 587);
    }

    public static function encryption(): string
    {
        return strtolower(trim((string)(getenv('SMTP_ENCRYPTION') ?: 'tls')));
    }

    public static function authEnabled(): bool
    {
        $val = getenv('SMTP_AUTH');
        if ($val === false || $val === '') {
            return true;
        }
        return in_array(strtolower(trim((string)$val)), ['1', 'true', 'yes', 'on'], true);
    }

    public static function username(): string
    {
        return trim((string)(getenv('SMTP_USERNAME') ?: ''));
    }

    public static function password(): string
    {
        return (string)(getenv('SMTP_PASSWORD') ?: '');
    }

    public static function fromAddress(): string
    {
        $from = trim((string)(getenv('MAIL_FROM_ADDRESS') ?: ''));
        return $from !== '' ? $from : self::username();
    }

    public static function fromName(): string
    {
        return trim((string)(getenv('MAIL_FROM_NAME') ?: 'SnapTask Security'));
    }

    public static function timeout(): int
    {
        return max(5, (int)(getenv('SMTP_TIMEOUT') ?: 15));
    }

    public static function otpExpirySeconds(): int
    {
        return max(60, (int)(getenv('OTP_EXPIRY_SECONDS') ?: 300));
    }

    public static function otpMaxAttempts(): int
    {
        return max(1, (int)(getenv('OTP_MAX_ATTEMPTS') ?: 5));
    }

    public static function resetTokenExpirySeconds(): int
    {
        return max(60, (int)(getenv('RESET_TOKEN_EXPIRY_SECONDS') ?: 600));
    }

    public static function isConfigured(): bool
    {
        if (self::host() === '' || self::fromAddress() === '') {
            return false;
        }
        if (self::authEnabled() && (self::username() === '' || self::password() === '')) {
            return false;
        }
        return true;
    }
}
