<?php
declare(strict_types=1);

namespace App\Middleware;

use App\Core\Request;

class AuthRateLimitMiddleware
{
    public function handle(Request $request): void
    {
        $maxAuthRequests = (int)(getenv('AUTH_RATE_LIMIT_MAX_REQUESTS') ?: 15);
        $decaySeconds = (int)(getenv('AUTH_RATE_LIMIT_DECAY_SECONDS') ?: 60);
        $scope = 'auth:' . $request->getPath();

        (new RateLimitMiddleware())->handle($request, $maxAuthRequests, $decaySeconds, $scope);
    }
}
