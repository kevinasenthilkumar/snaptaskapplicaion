<?php

namespace App\Controllers;

use App\Core\Request;
use App\Core\Response;
use App\Services\AuthService;
use App\Validators\AuthValidator;

class AuthController
{
    private AuthService $authService;

    public function __construct()
    {
        $this->authService = new AuthService();
    }

    public function register(Request $request): void
    {
        $validator = AuthValidator::validateRegister($request->body());
        if ($validator->fails()) {
            Response::validationError($validator->errors());
            return;
        }

        $data = $validator->validated();
        try {
            $result = $this->authService->register($data['name'], $data['email'], $data['password']);
            Response::created($result, 'User registered successfully');
        } catch (\InvalidArgumentException $e) {
            Response::error($e->getMessage(), 409, [], 'USER_ALREADY_EXISTS');
        } catch (\Throwable $e) {
            Response::serverError($e->getMessage());
        }
    }

    public function login(Request $request): void
    {
        $validator = AuthValidator::validateLogin($request->body());
        if ($validator->fails()) {
            Response::validationError($validator->errors());
            return;
        }

        $data = $validator->validated();
        $deviceName = $request->body('device_name', 'Android Device');
        $ip = $request->getClientIp();
        $userAgent = $request->getHeader('user-agent');

        try {
            $result = $this->authService->login($data['email'], $data['password'], $deviceName, $ip, $userAgent);
            Response::json($result, 'Login successful');
        } catch (\InvalidArgumentException $e) {
            Response::error($e->getMessage(), 401, [], 'INVALID_CREDENTIALS');
        } catch (\Throwable $e) {
            Response::serverError($e->getMessage());
        }
    }

    public function refresh(Request $request): void
    {
        $validator = AuthValidator::validateRefresh($request->body());
        if ($validator->fails()) {
            Response::validationError($validator->errors());
            return;
        }

        $refreshToken = (string)$request->body('refresh_token');
        try {
            $result = $this->authService->refresh($refreshToken, $request->getClientIp(), $request->getHeader('user-agent'));
            Response::json($result, 'Token refreshed successfully');
        } catch (\InvalidArgumentException $e) {
            Response::unauthorized($e->getMessage());
        } catch (\Throwable $e) {
            Response::serverError($e->getMessage());
        }
    }

    public function logout(Request $request): void
    {
        $this->authService->logout($request->getUserId(), $request->getTokenId());
        Response::json([], 'Logged out successfully');
    }

    public function me(Request $request): void
    {
        $user = $request->getUser();
        Response::json($user->toArray(), 'Authenticated user profile');
    }

    public function updateProfile(Request $request): void
    {
        $validator = AuthValidator::validateProfile($request->body());
        if ($validator->fails()) {
            Response::validationError($validator->errors());
            return;
        }

        $validated = $validator->validated();
        if (isset($validated['avatar_url']) && $validated['avatar_url'] !== null && $validated['avatar_url'] !== '') {
            $avatar = trim((string)$validated['avatar_url']);
            $isSafeHex = (bool)preg_match('/^#[0-9A-Fa-f]{6}$/', $avatar);
            $isSafeHttps = str_starts_with($avatar, 'https://') && filter_var($avatar, FILTER_VALIDATE_URL) !== false;
            if (!$isSafeHex && !$isSafeHttps) {
                Response::validationError(['avatar_url' => ['Avatar URL must be a valid https:// URL or #RRGGBB hex color.']]);
                return;
            }
            $validated['avatar_url'] = $avatar;
        }

        $user = $this->authService->updateProfile($request->getUserId(), $validated);
        Response::json($user->toArray(), 'Profile updated successfully');
    }

    public function changePassword(Request $request): void
    {
        $validator = AuthValidator::validateChangePassword($request->body());
        if ($validator->fails()) {
            Response::validationError($validator->errors());
            return;
        }

        $data = $validator->validated();
        try {
            $this->authService->changePassword($request->getUserId(), $data['current_password'], $data['new_password']);
            Response::json([], 'Password changed successfully');
        } catch (\InvalidArgumentException $e) {
            Response::error($e->getMessage(), 400, [], 'PASSWORD_MISMATCH');
        } catch (\Throwable $e) {
            Response::serverError($e->getMessage());
        }
    }
}
