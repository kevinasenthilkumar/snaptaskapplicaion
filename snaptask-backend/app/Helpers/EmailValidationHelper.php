<?php
declare(strict_types=1);

namespace App\Helpers;

class EmailValidationHelper
{
    /**
     * Validate email syntax strictly and optionally verify DNS MX/A domain records.
     * Note: Passing syntax + DNS checks never proves mailbox ownership — OTP confirmation is required.
     */
    public static function isValidFormat(string $email): bool
    {
        $normalized = strtolower(trim($email));
        if ($normalized === '' || mb_strlen($normalized) > 255) {
            return false;
        }
        if (!filter_var($normalized, FILTER_VALIDATE_EMAIL)) {
            return false;
        }

        $parts = explode('@', $normalized);
        if (count($parts) !== 2) {
            return false;
        }
        [$local, $domain] = $parts;
        if ($local === '' || $domain === '' || !str_contains($domain, '.') || str_starts_with($domain, '.') || str_ends_with($domain, '.')) {
            return false;
        }

        return true;
    }

    /**
     * Check whether the email domain has MX or A/AAAA DNS records.
     * Returns true when DNS resolves, false when the domain definitely does not exist.
     */
    public static function hasResolvableDomain(string $email): bool
    {
        if (!self::isValidFormat($email)) {
            return false;
        }
        $domain = substr(strrchr(strtolower(trim($email)), '@'), 1);
        if (!$domain) {
            return false;
        }
        if (!function_exists('checkdnsrr')) {
            return true;
        }

        return @checkdnsrr($domain, 'MX') || @checkdnsrr($domain, 'A') || @checkdnsrr($domain, 'AAAA');
    }
}
