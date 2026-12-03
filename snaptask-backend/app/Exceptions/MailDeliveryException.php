<?php
declare(strict_types=1);

namespace App\Exceptions;

use RuntimeException;

class MailDeliveryException extends RuntimeException
{
    private string $errorCode;

    public function __construct(string $message, string $errorCode = 'MAIL_DELIVERY_FAILED', ?\Throwable $previous = null)
    {
        parent::__construct($message, 0, $previous);
        $this->errorCode = $errorCode;
    }

    public function getErrorCode(): string
    {
        return $this->errorCode;
    }
}
