# Student Registration Portal

A simple static prototype for student details, UPI QR payment, confirmation and one-page A4 printing.

## Run locally
Open `index.html` in a modern browser, fill in the student name, address and roll number, scan the UPI QR code, tick the confirmation checkbox, confirm, then choose **Print A4 form**.

## Files
- `index.html` — registration page and print sheet
- `styles.css` — responsive styling and A4 print rules
- `app.js` — validation, application ID and print flow
- `assets/upi-qr.svg` — QR generated from the supplied UPI payment URI

## Prototype limitations
- No server/database: submissions are not stored or sent to any school.
- The checkbox records the student's declaration only; it does not verify bank/UPI payment.
- No fee amount was supplied, so no amount is displayed or embedded in the QR.
- This is a prototype, not a verified payment receipt or production multi-school service.