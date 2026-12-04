<?php
declare(strict_types=1);

namespace App\Middleware;

use App\Core\Database;
use App\Core\Jwt;
use App\Core\Request;
use App\Core\Response;
use App\Models\User;
use App\Repositories\UserRepository;

class AuthMiddleware
{
    public function handle(Request $request): void
    {
        $token = $request->getBearerToken();
        if (!$token) {
            Response::unauthorized('Authentication token missing. Please provide a valid Bearer token.');
            return;
        }

        $payload = Jwt::decode($token);
        if (
            !$payload ||
            !isset($payload['sub'], $payload['exp'], $payload['type']) ||
            $payload['type'] !== 'access'
        ) {
            Response::unauthorized('Invalid or expired authentication token.');
            return;
        }

        // Enforce immediate revocation when access tokens carry a session jti
        if (isset($payload['jti'])) {
            $userRepo = new UserRepository();
            $session = $userRepo->findSessionByTokenId((string)$payload['jti']);
            if (!$session) {
                Response::unauthorized('Session has been revoked or expired. Please sign in again.');
                return;
            }
            $request->setTokenId((string)$payload['jti']);
        }

        $userId = (int)$payload['sub'];
        $pdo = Database::getConnection();
        $stmt = $pdo->prepare('SELECT id, email, name, avatar_url, status, created_at, updated_at FROM users WHERE id = ? LIMIT 1');
        $stmt->execute([$userId]);
        $user = $stmt->fetchObject(User::class);

        if (!$user) {
            Response::unauthorized('User associated with this token no longer exists.');
            return;
        }

        if ($user->status !== 'active') {
            Response::forbidden('User account is currently ' . $user->status);
            return;
        }

        $request->setUser($user);
    }
}
