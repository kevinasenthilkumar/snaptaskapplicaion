<?php
declare(strict_types=1);

namespace App\Middleware;

use App\Core\Request;
use App\Core\Response;

class RateLimitMiddleware
{
    public function handle(
        Request $request,
        int $overrideMaxRequests = 0,
        int $overrideDecaySeconds = 0,
        string $scope = 'global'
    ): void {
        $maxRequests = $overrideMaxRequests > 0
            ? $overrideMaxRequests
            : (int)(getenv('RATE_LIMIT_MAX_REQUESTS') ?: 120);
        $decaySeconds = $overrideDecaySeconds > 0
            ? $overrideDecaySeconds
            : (int)(getenv('RATE_LIMIT_DECAY_SECONDS') ?: 60);

        $identity = $request->getClientIp() . ':' . $scope . ':' . ($request->getUser()?->id ?? 'guest');
        $clientIdentifier = hash('sha256', $identity);

        $cacheDir = dirname(__DIR__, 2) . '/storage/framework/ratelimit';
        if (!is_dir($cacheDir)) {
            @mkdir($cacheDir, 0750, true);
        }

        $file = "{$cacheDir}/{$clientIdentifier}.json";
        $now = time();

        $data = ['requests' => [], 'reset_at' => $now + $decaySeconds];
        if (file_exists($file)) {
            $content = file_get_contents($file);
            if ($content) {
                $decoded = json_decode($content, true);
                if (is_array($decoded)) {
                    $data = $decoded;
                }
            }
        }

        $data['requests'] = array_values(array_filter(
            $data['requests'] ?? [],
            fn($ts) => is_numeric($ts) && $ts > ($now - $decaySeconds)
        ));

        if (count($data['requests']) >= $maxRequests) {
            $retryAfter = max(1, (int)($data['reset_at'] ?? ($now + $decaySeconds)) - $now);
            header("Retry-After: {$retryAfter}");
            Response::rateLimited("Rate limit exceeded. Try again in {$retryAfter} seconds.");
            return;
        }

        $data['requests'][] = $now;
        $data['reset_at'] = $now + $decaySeconds;
        @file_put_contents($file, json_encode($data), LOCK_EX);

        header("X-RateLimit-Limit: {$maxRequests}");
        header('X-RateLimit-Remaining: ' . max(0, $maxRequests - count($data['requests'])));
    }
}
