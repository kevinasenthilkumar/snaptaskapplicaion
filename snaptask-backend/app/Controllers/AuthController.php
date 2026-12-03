<?php
declare(strict_types=1);

namespace App\Controllers;

use App\Core\Request;
use App\Core\Response;
use App\Exceptions\MailDeliveryException;
use App\Services\AuthService;
use App\Validators\AuthValidator;

class AuthController
{
    private AuthService $authService;

    public function __construct(?AuthService $authService = null)
    {
        $this->authService = $authService ?? new AuthService();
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
            $result = $this->authService->register(
                $data['name'],
                $data['email'],
                $data['password'],
                $request->getClientIp()
            );
            Response::created($result, 'Verification OTP sent to your email address');
        } catch (\InvalidArgumentException $e) {
            if ($e->getCode() === 409) {
                Response::error($e->getMessage(), 409, [], 'USER_ALREADY_EXISTS');
            } else {
                Response::error($e->getMessage(), 422, ['email' => [$e->getMessage()]], 'INVALID_EMAIL');
            }
        } catch (MailDeliveryException $e) {
            Response::error($e->getMessage(), 503, [], $e->getErrorCode());
        } catch (\RuntimeException $e) {
            Response::error($e->getMessage(), 503, [], 'MAIL_DELIVERY_FAILED');
        } catch (\Throwable $e) {
            Response::serverError($e->getMessage());
        }
    }

    public function verifyEmail(Request $request): void
    {
        $validator = AuthValidator::validateVerifyEmail($request->body());
        if ($validator->fails()) {
            Response::validationError($validator->errors());
            return;
        }

        $data = $validator->validated();
        $deviceName = $request->body('device_name', 'Android Device');

        try {
            $result = $this->authService->verifyRegistrationEmail(
                $data['email'],
                (string)$data['otp'],
                $deviceName,
                $request->getClientIp(),
                $request->getHeader('user-agent')
            );
            Response::json($result, 'Email verified successfully');
        } catch (\OutOfBoundsException $e) {
            Response::notFound($e->getMessage());
        } catch (\InvalidArgumentException $e) {
            Response::error($e->getMessage(), 422, [], 'INVALID_OTP');
        } catch (MailDeliveryException $e) {
            Response::error($e->getMessage(), 503, [], $e->getErrorCode());
        } catch (\RuntimeException $e) {
            Response::error($e->getMessage(), 400, [], 'OTP_EXPIRED_OR_LOCKED');
        } catch (\Throwable $e) {
            Response::serverError($e->getMessage());
        }
    }

    public function resendVerificationOtp(Request $request): void
    {
        $validator = AuthValidator::validateResendOtp($request->body());
        if ($validator->fails()) {
            Response::validationError($validator->errors());
            return;
        }

        $data = $validator->validated();
        try {
            $result = $this->authService->resendRegistrationOtp($data['email'], $request->getClientIp());
            Response::json($result, 'A new verification OTP has been sent to your email');
        } catch (\OutOfBoundsException $e) {
            Response::notFound($e->getMessage());
        } catch (\OverflowException $e) {
            Response::error($e->getMessage(), 429, [], 'OTP_COOLDOWN');
        } catch (\InvalidArgumentException $e) {
            Response::error($e->getMessage(), 400, [], 'ALREADY_VERIFIED');
        } catch (MailDeliveryException $e) {
            Response::error($e->getMessage(), 503, [], $e->getErrorCode());
        } catch (\RuntimeException $e) {
            Response::error($e->getMessage(), 503, [], 'MAIL_DELIVERY_FAILED');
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
        } catch (\DomainException $e) {
            Response::error($e->getMessage(), 403, [], 'EMAIL_NOT_VERIFIED');
        } catch (\InvalidArgumentException $e) {
            Response::error($e->getMessage(), 401, [], 'INVALID_CREDENTIALS');
        } catch (\Throwable $e) {
            Response::serverError($e->getMessage());
        }
    }

    public function forgotPassword(Request $request): void
    {
        $validator = AuthValidator::validateForgotPassword($request->body());
        if ($validator->fails()) {
            Response::validationError($validator->errors());
            return;
        }

        $data = $validator->validated();
        try {
            $result = $this->authService->requestPasswordReset($data['email'], $request->getClientIp());
            Response::json($result, 'Password reset OTP sent to your registered email');
        } catch (\OutOfBoundsException $e) {
            Response::error($e->getMessage(), 404, [], 'USER_NOT_FOUND');
        } catch (\OverflowException $e) {
            Response::error($e->getMessage(), 429, [], 'OTP_COOLDOWN');
        } catch (\InvalidArgumentException $e) {
            Response::error($e->getMessage(), 422, [], 'INVALID_EMAIL');
        } catch (MailDeliveryException $e) {
            Response::error($e->getMessage(), 503, [], $e->getErrorCode());
        } catch (\RuntimeException $e) {
            Response::error($e->getMessage(), 503, [], 'MAIL_DELIVERY_FAILED');
        } catch (\Throwable $e) {
            Response::serverError($e->getMessage());
        }
    }

    public function verifyForgotPasswordOtp(Request $request): void
    {
        $validator = AuthValidator::validateVerifyResetOtp($request->body());
        if ($validator->fails()) {
            Response::validationError($validator->errors());
            return;
        }

        $data = $validator->validated();
        try {
            $result = $this->authService->verifyPasswordResetOtp($data['email'], (string)$data['otp']);
            Response::json($result, 'OTP verified successfully');
        } catch (\OutOfBoundsException $e) {
            Response::error($e->getMessage(), 404, [], 'USER_NOT_FOUND');
        } catch (\InvalidArgumentException $e) {
            Response::error($e->getMessage(), 422, [], 'INVALID_OTP');
        } catch (MailDeliveryException $e) {
            Response::error($e->getMessage(), 503, [], $e->getErrorCode());
        } catch (\RuntimeException $e) {
            Response::error($e->getMessage(), 400, [], 'OTP_EXPIRED_OR_LOCKED');
        } catch (\Throwable $e) {
            Response::serverError($e->getMessage());
        }
    }

    public function resetPassword(Request $request): void
    {
        $validator = AuthValidator::validateResetPassword($request->body());
        if ($validator->fails()) {
            Response::validationError($validator->errors());
            return;
        }

        $data = $validator->validated();
        try {
            $this->authService->resetPasswordWithToken(
                $data['email'],
                (string)$data['reset_token'],
                $data['new_password'],
                $data['confirm_password']
            );
            Response::json([], 'Password reset successfully. You can now sign in with your new password.');
        } catch (\OutOfBoundsException $e) {
            Response::error($e->getMessage(), 404, [], 'USER_NOT_FOUND');
        } catch (\InvalidArgumentException $e) {
            Response::error($e->getMessage(), 422, [], 'INVALID_RESET_REQUEST');
        } catch (MailDeliveryException $e) {
            Response::error($e->getMessage(), 503, [], $e->getErrorCode());
        } catch (\RuntimeException $e) {
            Response::error($e->getMessage(), 400, [], 'RESET_TOKEN_INVALID_OR_EXPIRED');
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
        $this->authService->logout($request->getUserId());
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

        $user = $this->authService->updateProfile($request->getUserId(), $validator->validated());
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
            $this->authService->changePassword(
                $request->getUserId(),
                $data['current_password'],
                $data['new_password'],
                $data['confirm_password']
            );
            Response::json([], 'Password changed successfully');
        } catch (\InvalidArgumentException $e) {
            Response::error($e->getMessage(), 400, [], 'PASSWORD_MISMATCH');
        } catch (MailDeliveryException $e) {
            Response::error($e->getMessage(), 503, [], $e->getErrorCode());
        } catch (\Throwable $e) {
            Response::serverError($e->getMessage());
        }
    }
}
