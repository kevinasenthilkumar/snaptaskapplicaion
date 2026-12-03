/**
 * SnapTask Gmail HTTPS Relay (Google Apps Script Web App)
 *
 * Deploy under the snaptask4@gmail.com account when the local server is behind a
 * firewall that blocks outbound SMTP ports 587 and 465 (while HTTPS port 443 is open).
 *
 * Setup (takes ~1 minute):
 * 1. Sign into Google as snaptask4@gmail.com and open https://script.google.com/
 * 2. Click "New project", paste this entire file, and save.
 * 3. Replace CHANGE_ME_SECRET_KEY below with a random secret string and put the
 *    exact same secret into snaptask-backend/.env as MAIL_HTTPS_RELAY_SECRET=...
 * 4. Click "Deploy" -> "New deployment" -> Type: "Web app":
 *      - Execute as: Me (snaptask4@gmail.com)
 *      - Who has access: Anyone
 * 5. Authorize Gmail sending permissions when prompted, copy the Web app URL
 *    (https://script.google.com/macros/s/.../exec), and put it into
 *    snaptask-backend/.env as MAIL_HTTPS_RELAY_URL=...
 */

const RELAY_SECRET = 'CHANGE_ME_SECRET_KEY';

function doPost(e) {
  try {
    const data = JSON.parse(e.postData.contents || '{}');

    if (!RELAY_SECRET || data.secret !== RELAY_SECRET) {
      return jsonResponse({ success: false, error: 'Unauthorized relay secret' });
    }

    if (!data.to || !data.subject) {
      return jsonResponse({ success: false, error: 'Missing required fields (to, subject)' });
    }

    GmailApp.sendEmail(
      String(data.to),
      String(data.subject),
      String(data.text_body || ''),
      {
        name: String(data.from_name || 'SnapTask'),
        htmlBody: String(data.html_body || ''),
      }
    );

    return jsonResponse({ success: true });
  } catch (err) {
    return jsonResponse({ success: false, error: err && err.message ? err.message : String(err) });
  }
}

function jsonResponse(obj) {
  return ContentService
    .createTextOutput(JSON.stringify(obj))
    .setMimeType(ContentService.MimeType.JSON);
}
