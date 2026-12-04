<?php
declare(strict_types=1);

namespace App\Config;

class AiService
{
    public static function url(): string
    {
        return rtrim(getenv('AI_SERVICE_URL') ?: 'http://localhost:8001', '/');
    }

    public static function key(): string
    {
        $key = getenv('AI_SERVICE_KEY') ?: '';
        if ($key === '') {
            throw new \RuntimeException('AI_SERVICE_KEY is not configured in environment.');
        }
        return $key;
    }

    public static function timeout(): int
    {
        return (int)(getenv('AI_SERVICE_TIMEOUT') ?: 30);
    }
}

