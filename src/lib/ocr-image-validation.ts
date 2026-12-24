/**
 * Verifies decoded image bytes start with genuine JPEG, PNG, or WebP magic headers
 * before forwarding payloads to the paid Gemini Vision API.
 */
export function validateOcrImageMagicBytes(buf: Buffer, mimeType: string): boolean {
    if (buf.length < 32 || buf.length > 2_000_000) return false;
    if (mimeType === "image/jpeg") {
        return buf[0] === 0xff && buf[1] === 0xd8 && buf[2] === 0xff;
    }
    if (mimeType === "image/png") {
        return (
            buf[0] === 0x89 &&
            buf[1] === 0x50 &&
            buf[2] === 0x4e &&
            buf[3] === 0x47 &&
            buf[4] === 0x0d &&
            buf[5] === 0x0a &&
            buf[6] === 0x1a &&
            buf[7] === 0x0a
        );
    }
    if (mimeType === "image/webp") {
        return (
            buf.subarray(0, 4).toString("ascii") === "RIFF" &&
            buf.subarray(8, 12).toString("ascii") === "WEBP"
        );
    }
    return false;
}
