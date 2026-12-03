<?php
declare(strict_types=1);

namespace Tests\Integration;

use App\Helpers\EmailValidationHelper;
use App\Services\AuthService;
use App\Services\MailServiceInterface;
use PHPUnit\Framework\TestCase;

class PasswordOtpAuthTest extends TestCase
{
    public function testEmailFormatValidation(): void
    {
        $this->assertTrue(EmailValidationHelper::isValidFormat('user.name@gmail.com'));
        $this->assertFalse(EmailValidationHelper::isValidFormat('not-an-email'));
        $this->assertFalse(EmailValidationHelper::isValidFormat('user@localhost'));
    }

    public function testOtpHashVerificationAndSingleUsePasswordHashing(): void
    {
        $otp = (string)random_int(100000, 999999);
        $hash = password_hash($otp, PASSWORD_BCRYPT);

        $this->assertNotEquals($otp, $hash);
        $this->assertTrue(password_verify($otp, $hash));
        $this->assertFalse(password_verify('000000', $hash));
    }
}
