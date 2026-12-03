<?php
declare(strict_types=1);

namespace App\Services;

use App\Config\App;
use App\Config\Mail;
use App\Core\Logger;
use App\Exceptions\MailDeliveryException;
use PHPMailer\PHPMailer\Exception as PHPMailerException;
use PHPMailer\PHPMailer\PHPMailer;

class MailService implements MailServiceInterface
{
    public function sendRegistrationOtpEmail(string $toEmail, string $userName, string $otp, int $expiryMinutes): void
    {
        $safeName = htmlspecialchars($userName, ENT_QUOTES, 'UTF-8');
        $safeOtp = htmlspecialchars($otp, ENT_QUOTES, 'UTF-8');
        $timestamp = date('Y-m-d H:i:s T');

        $subject = 'SnapTask – Verify Your Email Address (OTP)';
        $html = $this->buildTemplate(
            heading: 'Verify Your Email Address',
            greeting: "Hello {$safeName},",
            bodyHtml: "<p>Thank you for registering with <strong>SnapTask</strong>. Please enter the following one-time verification code in the app to verify email ownership and activate your account:</p>
                       <div style='margin:24px 0;padding:18px;background:#151924;border:1px solid #FAB818;border-radius:12px;text-align:center;'>
                           <span style='font-size:32px;font-weight:700;letter-spacing:8px;color:#FAB818;'>{$safeOtp}</span>
                       </div>
                       <p><strong>Validity:</strong> This code expires in <strong>{$expiryMinutes} minutes</strong> and can only be used once.</p>
                       <p style='color:#9AA3B5;font-size:13px;'><strong>Activity:</strong> Account Registration Verification<br><strong>Date &amp; Time:</strong> {$timestamp}</p>
                       <p style='color:#9AA3B5;font-size:13px;'><strong>Security Notice:</strong> Never share this OTP with anyone. If you did not create a SnapTask account, please ignore this email.</p>"
        );
        $text = "Hello {$userName},\n\n"
            . "Your SnapTask email verification OTP is: {$otp}\n"
            . "This code expires in {$expiryMinutes} minutes and is single-use.\n\n"
            . "Activity: Account Registration Verification\n"
            . "Date & Time: {$timestamp}\n"
            . "Security Notice: Never share this code with anyone. If you did not create a SnapTask account, ignore this email.\n";

        $this->send($toEmail, $userName, $subject, $html, $text);
    }

    public function sendEmailVerifiedNotification(string $toEmail, string $userName): void
    {
        $safeName = htmlspecialchars($userName, ENT_QUOTES, 'UTF-8');
        $timestamp = date('Y-m-d H:i:s T');

        $subject = 'SnapTask – Email Verified Successfully';
        $html = $this->buildTemplate(
            heading: 'Email Verified & Account Active',
            greeting: "Hello {$safeName},",
            bodyHtml: "<p>Your email address has been successfully verified and your <strong>SnapTask</strong> account is now active.</p>
                       <p style='color:#9AA3B5;font-size:13px;'><strong>Activity:</strong> Successful Email Verification<br><strong>Date &amp; Time:</strong> {$timestamp}</p>
                       <p style='color:#9AA3B5;font-size:13px;'><strong>Security Notice:</strong> If you did not verify or register this account, please contact SnapTask support immediately.</p>"
        );
        $text = "Hello {$userName},\n\n"
            . "Your email address has been verified and your SnapTask account is now active.\n\n"
            . "Activity: Successful Email Verification\n"
            . "Date & Time: {$timestamp}\n"
            . "Security Notice: If you did not perform this action, please contact support immediately.\n";

        $this->send($toEmail, $userName, $subject, $html, $text);
    }

    public function sendPasswordResetOtpEmail(string $toEmail, string $userName, string $otp, int $expiryMinutes): void
    {
        $safeName = htmlspecialchars($userName, ENT_QUOTES, 'UTF-8');
        $safeOtp = htmlspecialchars($otp, ENT_QUOTES, 'UTF-8');
        $timestamp = date('Y-m-d H:i:s T');

        $subject = 'SnapTask – Password Reset Verification Code';
        $html = $this->buildTemplate(
            heading: 'Password Reset Request',
            greeting: "Hello {$safeName},",
            bodyHtml: "<p>We received a request to reset the password for your <strong>SnapTask</strong> account. Use the verification code below to continue:</p>
                       <div style='margin:24px 0;padding:18px;background:#151924;border:1px solid #FAB818;border-radius:12px;text-align:center;'>
                           <span style='font-size:32px;font-weight:700;letter-spacing:8px;color:#FAB818;'>{$safeOtp}</span>
                       </div>
                       <p><strong>Validity:</strong> This code expires in <strong>{$expiryMinutes} minutes</strong>, is single-use, and has limited verification attempts.</p>
                       <p style='color:#9AA3B5;font-size:13px;'><strong>Activity:</strong> Forgot Password OTP Request<br><strong>Date &amp; Time:</strong> {$timestamp}</p>
                       <p style='color:#9AA3B5;font-size:13px;'><strong>Security Notice:</strong> SnapTask will never email your password or ask for this code. If you did not request a password reset, your account remains secure and you may disregard this email.</p>"
        );
        $text = "Hello {$userName},\n\n"
            . "Your SnapTask password reset OTP is: {$otp}\n"
            . "This code expires in {$expiryMinutes} minutes and is single-use.\n\n"
            . "Activity: Forgot Password OTP Request\n"
            . "Date & Time: {$timestamp}\n"
            . "Security Notice: If you did not request a password reset, ignore this email.\n";

        $this->send($toEmail, $userName, $subject, $html, $text);
    }

    public function sendPasswordResetConfirmationEmail(string $toEmail, string $userName): void
    {
        $safeName = htmlspecialchars($userName, ENT_QUOTES, 'UTF-8');
        $timestamp = date('Y-m-d H:i:s T');

        $subject = 'SnapTask – Your Password Was Reset';
        $html = $this->buildTemplate(
            heading: 'Password Reset Successful',
            greeting: "Hello {$safeName},",
            bodyHtml: "<p>Your <strong>SnapTask</strong> account password was successfully reset. All previous active sessions have been signed out for your protection.</p>
                       <p style='color:#9AA3B5;font-size:13px;'><strong>Activity:</strong> Password Reset Completed<br><strong>Date &amp; Time:</strong> {$timestamp}</p>
                       <p style='color:#9AA3B5;font-size:13px;'><strong>Security Notice:</strong> For your safety, your password is never included in email notifications. If you did not authorize this reset, secure your account immediately.</p>"
        );
        $text = "Hello {$userName},\n\n"
            . "Your SnapTask account password was successfully reset.\n\n"
            . "Activity: Password Reset Completed\n"
            . "Date & Time: {$timestamp}\n"
            . "Security Notice: If you did not authorize this reset, secure your account immediately.\n";

        $this->send($toEmail, $userName, $subject, $html, $text);
    }

    public function sendPasswordChangedNotificationEmail(string $toEmail, string $userName): void
    {
        $safeName = htmlspecialchars($userName, ENT_QUOTES, 'UTF-8');
        $timestamp = date('Y-m-d H:i:s T');

        $subject = 'SnapTask – Security Alert: Password Changed';
        $html = $this->buildTemplate(
            heading: 'Password Changed',
            greeting: "Hello {$safeName},",
            bodyHtml: "<p>This is a confirmation that your <strong>SnapTask</strong> account password was updated from Settings.</p>
                       <p style='color:#9AA3B5;font-size:13px;'><strong>Activity:</strong> Account Password Changed<br><strong>Date &amp; Time:</strong> {$timestamp}</p>
                       <p style='color:#9AA3B5;font-size:13px;'><strong>Security Notice:</strong> Your password is never shown in notifications. If you did not make this change, use Forgot Password immediately to regain access and secure your account.</p>"
        );
        $text = "Hello {$userName},\n\n"
            . "Your SnapTask account password was changed from Settings.\n\n"
            . "Activity: Account Password Changed\n"
            . "Date & Time: {$timestamp}\n"
            . "Security Notice: If you did not make this change, use Forgot Password immediately to secure your account.\n";

        $this->send($toEmail, $userName, $subject, $html, $text);
    }

    private function buildTemplate(string $heading, string $greeting, string $bodyHtml): string
    {
        $appName = htmlspecialchars(App::name(), ENT_QUOTES, 'UTF-8');
        $safeHeading = htmlspecialchars($heading, ENT_QUOTES, 'UTF-8');

        return "<!DOCTYPE html>
<html>
<head><meta charset='UTF-8'></head>
<body style='margin:0;padding:24px;background:#0B0D14;font-family:Arial,Helvetica,sans-serif;color:#FFFFFF;'>
  <div style='max-width:560px;margin:0 auto;background:#10131C;border:1px solid #232A3B;border-radius:16px;padding:28px;'>
    <div style='color:#FAB818;font-size:13px;font-weight:700;letter-spacing:1.2px;text-transform:uppercase;margin-bottom:8px;'>{$appName}</div>
    <h2 style='margin:0 0 16px 0;font-size:22px;color:#FFFFFF;'>{$safeHeading}</h2>
    <p style='margin:0 0 14px 0;color:#E5E7EB;'>{$greeting}</p>
    <div style='color:#D1D5DB;font-size:14px;line-height:1.6;'>{$bodyHtml}</div>
    <hr style='border:none;border-top:1px solid #232A3B;margin:24px 0 14px 0;'>
    <p style='margin:0;color:#656F84;font-size:12px;'>This is an automated security email from {$appName}. Please do not reply.</p>
  </div>
</body>
</html>";
    }

    private function send(string $toEmail, string $toName, string $subject, string $htmlBody, string $textBody): void
    {
        $missingKeys = Mail::missingConfigKeys();
        if (!empty($missingKeys)) {
            Logger::error('Mail configuration is incomplete in .env.', [
                'missing_keys' => $missingKeys,
                'transport' => Mail::transport(),
                'host' => Mail::host(),
                'port' => Mail::port(),
            ]);
            throw new MailDeliveryException(
                'Email service is not configured on the server. Missing in .env: ' . implode(', ', $missingKeys) . '.',
                'SMTP_NOT_CONFIGURED'
            );
        }

        $transport = Mail::transport();
        if ($transport === 'https_relay') {
            $this->sendViaHttpsRelay($toEmail, $toName, $subject, $htmlBody, $textBody);
            return;
        }

        $host = Mail::host();
        $port = Mail::port();
        $encryption = Mail::encryption();
        $timeout = Mail::timeout();

        // Distinguish TCP/firewall reachability failures before PHPMailer handshake
        $connectTarget = ($encryption === 'ssl' || $encryption === 'smtps')
            ? "ssl://{$host}:{$port}"
            : "tcp://{$host}:{$port}";
        $errno = 0;
        $errstr = '';
        $probeTimeout = Mail::hasHttpsRelay() ? min($timeout, 2) : min($timeout, 5);
        $socket = @stream_socket_client($connectTarget, $errno, $errstr, $probeTimeout);
        if ($socket === false) {
            if ($transport === 'auto' && Mail::hasHttpsRelay()) {
                Logger::warning('Outbound SMTP port unreachable; falling back to HTTPS mail relay.', [
                    'host' => $host,
                    'port' => $port,
                    'errno' => $errno,
                ]);
                $this->sendViaHttpsRelay($toEmail, $toName, $subject, $htmlBody, $textBody);
                return;
            }

            Logger::error('SMTP network/firewall connection failed.', [
                'host' => $host,
                'port' => $port,
                'encryption' => $encryption,
                'errno' => $errno,
                'error' => $errstr !== '' ? $errstr : 'Connection timed out or refused',
            ]);
            throw new MailDeliveryException(
                "Unable to connect to SMTP server {$host}:{$port} (" . ($errstr !== '' ? $errstr : 'connection timed out') . "). Outbound port {$port} may be blocked by a firewall.",
                'SMTP_NETWORK_ERROR'
            );
        }
        fclose($socket);

        $mail = new PHPMailer(true);
        try {
            $mail->SMTPDebug = 0;
            $mail->isSMTP();
            $mail->Host = $host;
            $mail->Port = $port;
            $mail->Timeout = $timeout;
            $mail->SMTPAuth = Mail::authEnabled();
            if ($mail->SMTPAuth) {
                $mail->Username = Mail::username();
                $mail->Password = Mail::password();
            }

            if ($encryption === 'ssl' || $encryption === 'smtps') {
                $mail->SMTPSecure = PHPMailer::ENCRYPTION_SMTPS;
            } elseif ($encryption === 'tls' || $encryption === 'starttls') {
                $mail->SMTPSecure = PHPMailer::ENCRYPTION_STARTTLS;
            } else {
                $mail->SMTPSecure = '';
                $mail->SMTPAutoTLS = false;
            }

            $mail->CharSet = 'UTF-8';
            $mail->setFrom(Mail::fromAddress(), Mail::fromName());
            $mail->addAddress($toEmail, $toName !== '' ? $toName : $toEmail);

            $mail->isHTML(true);
            $mail->Subject = $subject;
            $mail->Body = $htmlBody;
            $mail->AltBody = $textBody;

            $mail->send();
            Logger::info('Email sent successfully via PHPMailer SMTP.', [
                'to' => $toEmail,
                'subject' => $subject,
                'host' => $host,
                'port' => $port,
            ]);
        } catch (PHPMailerException $e) {
            $rawMsg = $e->getMessage();
            $lower = strtolower($rawMsg);
            $errorCode = 'MAIL_DELIVERY_FAILED';
            $publicMsg = 'Failed to deliver email via SMTP.';

            if (str_contains($lower, 'authenticate') || str_contains($lower, '535') || str_contains($lower, 'username and password')) {
                $errorCode = 'SMTP_AUTH_ERROR';
                $publicMsg = "SMTP authentication failed on {$host}:{$port}. Verify SMTP_USERNAME and App Password in .env.";
            } elseif (str_contains($lower, 'tls') || str_contains($lower, 'ssl') || str_contains($lower, 'certificate') || str_contains($lower, 'crypto')) {
                $errorCode = 'SMTP_TLS_ERROR';
                $publicMsg = "SMTP TLS/SSL handshake failed on {$host}:{$port}. Check SMTP_ENCRYPTION and CA certificates.";
            } elseif (str_contains($lower, 'connect') || str_contains($lower, 'timed out') || str_contains($lower, 'failed to connect')) {
                $errorCode = 'SMTP_NETWORK_ERROR';
                $publicMsg = "SMTP connection failed to {$host}:{$port}. Outbound SMTP port may be blocked by a firewall.";
            }

            Logger::error('PHPMailer SMTP failure.', [
                'error_code' => $errorCode,
                'to' => $toEmail,
                'subject' => $subject,
                'host' => $host,
                'port' => $port,
                'reason' => $rawMsg,
            ]);
            throw new MailDeliveryException($publicMsg, $errorCode, $e);
        }
    }

    private function sendViaHttpsRelay(
        string $toEmail,
        string $toName,
        string $subject,
        string $htmlBody,
        string $textBody
    ): void {
        if (!function_exists('curl_init')) {
            throw new MailDeliveryException('PHP cURL extension is required for HTTPS mail relay.', 'MAIL_DELIVERY_FAILED');
        }

        $relayUrl = Mail::httpsRelayUrl();
        $payload = json_encode([
            'secret' => Mail::httpsRelaySecret(),
            'to' => $toEmail,
            'to_name' => $toName,
            'from_name' => Mail::fromName(),
            'subject' => $subject,
            'html_body' => $htmlBody,
            'text_body' => $textBody,
        ], JSON_UNESCAPED_SLASHES | JSON_UNESCAPED_UNICODE);

        $ch = curl_init($relayUrl);
        curl_setopt_array($ch, [
            CURLOPT_POST => true,
            CURLOPT_POSTFIELDS => $payload,
            CURLOPT_HTTPHEADER => [
                'Content-Type: application/json',
                'Accept: application/json',
            ],
            CURLOPT_RETURNTRANSFER => true,
            CURLOPT_FOLLOWLOCATION => true,
            CURLOPT_MAXREDIRS => 5,
            CURLOPT_TIMEOUT => Mail::timeout(),
            CURLOPT_CONNECTTIMEOUT => 10,
        ]);

        $responseBody = curl_exec($ch);
        $curlErrno = curl_errno($ch);
        $curlError = curl_error($ch);
        $httpCode = (int)curl_getinfo($ch, CURLINFO_HTTP_CODE);
        curl_close($ch);

        if ($curlErrno !== 0 || $responseBody === false) {
            Logger::error('HTTPS mail relay transport error.', [
                'to' => $toEmail,
                'subject' => $subject,
                'curl_errno' => $curlErrno,
                'error' => $curlError,
            ]);
            throw new MailDeliveryException(
                'Unable to reach HTTPS mail relay: ' . ($curlError !== '' ? $curlError : 'network error'),
                'SMTP_NETWORK_ERROR'
            );
        }

        $decoded = json_decode((string)$responseBody, true);
        if ($httpCode < 200 || $httpCode >= 300 || !is_array($decoded) || empty($decoded['success'])) {
            $errMsg = is_array($decoded) && !empty($decoded['error'])
                ? (string)$decoded['error']
                : "HTTP {$httpCode} from HTTPS mail relay";
            Logger::error('HTTPS mail relay rejected email delivery.', [
                'to' => $toEmail,
                'subject' => $subject,
                'http_code' => $httpCode,
                'error' => $errMsg,
            ]);
            throw new MailDeliveryException('HTTPS mail relay failed: ' . $errMsg, 'MAIL_DELIVERY_FAILED');
        }

        Logger::info('Email sent successfully via HTTPS mail relay.', [
            'to' => $toEmail,
            'subject' => $subject,
        ]);
    }
}
