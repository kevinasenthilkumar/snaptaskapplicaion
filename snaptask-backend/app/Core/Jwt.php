<?php
declare(strict_types=1);

namespace App\Core;

/**
 * Pure PHP JSON Web Token (JWT) Implementation
 * RFC 7519 compliant with strict HS256 verification
 */
class Jwt
{
    private static function resolveSecret(?string $secret = null): string
    {
        $resolved = $secret ?? (getenv('JWT_SECRET') ?: '');
        if ($resolved === '' || strlen($resolved) < 32) {
            throw new \RuntimeException('JWT_SECRET must be configured with at least 32 characters.');
        }
        return $resolved;
    }

    private static function base64UrlEncode(string $data): string
    {
        return rtrim(strtr(base64_encode($data), '+/', '-_'), '=');
    }

    private static function base64UrlDecode(string $data): string|false
    {
        $remainder = strlen($data) % 4;
        if ($remainder) {
            $data .= str_repeat('=', 4 - $remainder);
        }
        return base64_decode(strtr($data, '-_', '+/'), true);
    }

    /**
     * Generate a signed JWT
     */
    public static function encode(array $payload, ?string $secret = null, int $expirySeconds = 3600): string
    {
        $secret = self::resolveSecret($secret);

        $header = [
            'typ' => 'JWT',
            'alg' => 'HS256',
        ];

        $now = time();
        $payload['iat'] = $payload['iat'] ?? $now;
        $payload['exp'] = $payload['exp'] ?? ($now + $expirySeconds);

        $headerEncoded = self::base64UrlEncode((string)json_encode($header));
        $payloadEncoded = self::base64UrlEncode((string)json_encode($payload));

        $signature = hash_hmac('sha256', "{$headerEncoded}.{$payloadEncoded}", $secret, true);
        $signatureEncoded = self::base64UrlEncode($signature);

        return "{$headerEncoded}.{$payloadEncoded}.{$signatureEncoded}";
    }

    /**
     * Decode and strictly verify a signed HS256 JWT.
     * Returns null if invalid, tampered, unsupported alg, missing exp, or expired.
     */
    public static function decode(string $token, ?string $secret = null): ?array
    {
        $secret = self::resolveSecret($secret);
        $parts = explode('.', $token);

        if (count($parts) !== 3) {
            return null;
        }

        [$headerEncoded, $payloadEncoded, $signatureEncoded] = $parts;

        $headerJson = self::base64UrlDecode($headerEncoded);
        if ($headerJson === false) {
            return null;
        }
        $header = json_decode($headerJson, true);
        if (!is_array($header) || ($header['alg'] ?? '') !== 'HS256' || (($header['typ'] ?? 'JWT') !== 'JWT')) {
            return null;
        }

        $expectedSig = self::base64UrlEncode(
            hash_hmac('sha256', "{$headerEncoded}.{$payloadEncoded}", $secret, true)
        );

        if (!hash_equals($expectedSig, $signatureEncoded)) {
            return null;
        }

        $payloadJson = self::base64UrlDecode($payloadEncoded);
        if ($payloadJson === false) {
            return null;
        }
        $payload = json_decode($payloadJson, true);
        if (!is_array($payload)) {
            return null;
        }

        if (!isset($payload['exp']) || !is_numeric($payload['exp']) || (int)$payload['exp'] <= time()) {
            return null;
        }

        return $payload;
    }
}
