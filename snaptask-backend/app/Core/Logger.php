<?php
declare(strict_types=1);

namespace App\Core;

/**
 * Structured File-based Logger with Automatic Secret & PII Redaction
 */
class Logger
{
    private const SENSITIVE_KEYS = [
        'password',
        'current_password',
        'new_password',
        'password_hash',
        'token',
        'access_token',
        'refresh_token',
        'authorization',
        'api_key',
        'jwt_secret',
        'ocr_text',
        'secret',
    ];

    private static function sanitizeMessage(string $message): string
    {
        $message = preg_replace('/Bearer\s+[A-Za-z0-9\-._~+\/]+=*/i', 'Bearer [REDACTED]', $message) ?? $message;
        return str_replace(["\r", "\n"], ' ', $message);
    }

    private static function sanitizeContext(array $context): array
    {
        $clean = [];
        foreach ($context as $key => $value) {
            $lowerKey = strtolower((string)$key);
            $isSensitive = false;
            foreach (self::SENSITIVE_KEYS as $needle) {
                if (str_contains($lowerKey, $needle)) {
                    $isSensitive = true;
                    break;
                }
            }

            if ($isSensitive) {
                $clean[$key] = '[REDACTED]';
            } elseif (is_array($value)) {
                $clean[$key] = self::sanitizeContext($value);
            } elseif (is_string($value)) {
                $clean[$key] = self::sanitizeMessage($value);
            } else {
                $clean[$key] = $value;
            }
        }
        return $clean;
    }

    private static function write(string $level, string $message, array $context = []): void
    {
        $logDir = dirname(__DIR__, 2) . '/storage/logs';
        if (!is_dir($logDir)) {
            @mkdir($logDir, 0750, true);
        }

        $date = date('Y-m-d');
        $logFile = "{$logDir}/app-{$date}.log";

        $timestamp = date('Y-m-d H:i:s');
        $safeMessage = self::sanitizeMessage($message);
        $safeContext = self::sanitizeContext($context);
        $contextStr = !empty($safeContext) ? ' ' . json_encode($safeContext, JSON_UNESCAPED_SLASHES) : '';
        $line = "[{$timestamp}] [{$level}] {$safeMessage}{$contextStr}" . PHP_EOL;

        @file_put_contents($logFile, $line, FILE_APPEND | LOCK_EX);
    }

    public static function info(string $message, array $context = []): void
    {
        self::write('INFO', $message, $context);
    }

    public static function debug(string $message, array $context = []): void
    {
        if (filter_var(getenv('APP_DEBUG'), FILTER_VALIDATE_BOOLEAN)) {
            self::write('DEBUG', $message, $context);
        }
    }

    public static function warning(string $message, array $context = []): void
    {
        self::write('WARNING', $message, $context);
    }

    public static function error(string $message, array $context = []): void
    {
        self::write('ERROR', $message, $context);
    }
}
