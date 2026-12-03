<?php
declare(strict_types=1);

namespace App\Config;

class Mail
{
    private static function env(string $key, string $default = ''): string
    {
        if (isset($_ENV[$key]) && $_ENV[$key] !== '') {
            return (string)$_ENV[$key];
        }
        $val = getenv($key);
        if ($val !== false && $val !== '') {
            return (string)$val;
        }
        return $default;
    }

    public static function host(): string
    {
        return trim(self::env('SMTP_HOST', 'smtp.gmail.com'));
    }

    public static function port(): int
    {
        return (int)self::env('SMTP_PORT', '587');
    }

    public static function encryption(): string
    {
        return strtolower(trim(self::env('SMTP_ENCRYPTION', 'tls')));
    }

    public static function authEnabled(): bool
    {
        $val = self::env('SMTP_AUTH', 'true');
        return in_array(strtolower(trim($val)), ['1', 'true', 'yes', 'on'], true);
    }

    public static function username(): string
    {
        return trim(self::env('SMTP_USERNAME', ''));
    }

    public static function password(): string
    {
        $password = self::env('SMTP_PASSWORD', '');
        if ($password !== '' && str_contains(strtolower(self::host()), 'gmail.com')) {
            // Google displays 16-char App Passwords in 4-character space-separated groups
            $password = preg_replace('/\s+/', '', $password) ?? $password;
        }
        return $password;
    }

    public static function fromAddress(): string
    {
        $from = trim(self::env('MAIL_FROM_ADDRESS', ''));
        return $from !== '' ? $from : self::username();
    }

    public static function fromName(): string
    {
        return trim(self::env('MAIL_FROM_NAME', 'SnapTask Security'));
    }

    public static function timeout(): int
    {
        return max(5, (int)self::env('SMTP_TIMEOUT', '15'));
    }

    public static function otpExpirySeconds(): int
    {
        return max(60, (int)self::env('OTP_EXPIRY_SECONDS', '300'));
    }

    public static function otpMaxAttempts(): int
    {
        return max(1, (int)self::env('OTP_MAX_ATTEMPTS', '5'));
    }

    public static function resetTokenExpirySeconds(): int
    {
        return max(60, (int)self::env('RESET_TOKEN_EXPIRY_SECONDS', '600'));
    }

    public static function transport(): string
    {
        $val = strtolower(trim(self::env('MAIL_TRANSPORT', 'auto')));
        return in_array($val, ['smtp', 'https_relay', 'auto'], true) ? $val : 'auto';
    }

    public static function httpsRelayUrl(): string
    {
        return trim(self::env('MAIL_HTTPS_RELAY_URL', ''));
    }

    public static function httpsRelaySecret(): string
    {
        return trim(self::env('MAIL_HTTPS_RELAY_SECRET', ''));
    }

    public static function hasHttpsRelay(): bool
    {
        $url = self::httpsRelayUrl();
        return $url !== '' && filter_var($url, FILTER_VALIDATE_URL) !== false;
    }

    public static function missingConfigKeys(): array
    {
        if (self::transport() === 'https_relay') {
            return self::hasHttpsRelay() ? [] : ['MAIL_HTTPS_RELAY_URL'];
        }

        $missing = [];
        if (self::host() === '') {
            $missing[] = 'SMTP_HOST';
        }
        if (self::authEnabled()) {
            if (self::username() === '') {
                $missing[] = 'SMTP_USERNAME';
            }
            if (self::password() === '') {
                $missing[] = 'SMTP_PASSWORD';
            }
        }
        if (self::fromAddress() === '') {
            $missing[] = 'MAIL_FROM_ADDRESS';
        }
        if (!empty($missing) && self::transport() === 'auto' && self::hasHttpsRelay()) {
            return [];
        }
        return $missing;
    }

    public static function isConfigured(): bool
    {
        return empty(self::missingConfigKeys());
    }
}
