<?php
declare(strict_types=1);

namespace App\Middleware;

use App\Core\Request;
use App\Core\Response;

class CorsMiddleware
{
    public function handle(Request $request): void
    {
        $rawAllowed = trim((string)(getenv('CORS_ALLOWED_ORIGINS') ?: 'http://localhost:5173,http://127.0.0.1:5173'));
        $requestOrigin = $_SERVER['HTTP_ORIGIN'] ?? '';

        if ($rawAllowed === '*') {
            // Never pair wildcard origin with Access-Control-Allow-Credentials: true
            header('Access-Control-Allow-Origin: *');
        } else {
            $allowedList = array_values(array_filter(array_map('trim', explode(',', $rawAllowed))));
            if ($requestOrigin !== '' && in_array($requestOrigin, $allowedList, true)) {
                header("Access-Control-Allow-Origin: {$requestOrigin}");
                header('Vary: Origin');
            }
        }

        header('Access-Control-Allow-Methods: GET, POST, PUT, DELETE, OPTIONS, PATCH');
        header('Access-Control-Allow-Headers: Authorization, Content-Type, Accept, X-Requested-With, Origin');
        header('Access-Control-Max-Age: 86400');

        if ($request->getMethod() === 'OPTIONS') {
            Response::json(['cors' => true], 'Preflight OK', 200);
        }
    }
}
