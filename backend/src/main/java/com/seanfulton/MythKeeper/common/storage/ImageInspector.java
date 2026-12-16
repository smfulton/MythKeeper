package com.seanfulton.MythKeeper.common.storage;

import com.seanfulton.MythKeeper.common.exception.BadRequestException;

/**
 * Tells PNG, JPEG and WebP images apart by their bytes (never the file name) and reads their
 * width and height from the header, without decoding the picture. That keeps a huge or
 * hostile file from using up memory.
 */
public final class ImageInspector {

    private static final byte[] PNG_SIGNATURE = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A};

    private ImageInspector() {}

    public static ImageInfo inspect(byte[] data) {
        if (data == null || data.length < 16) {
            throw notAnImage();
        }
        if (startsWith(data, PNG_SIGNATURE)) {
            return png(data);
        }
        if ((data[0] & 0xFF) == 0xFF && (data[1] & 0xFF) == 0xD8 && (data[2] & 0xFF) == 0xFF) {
            return jpeg(data);
        }
        if (ascii(data, 0, "RIFF") && ascii(data, 8, "WEBP")) {
            return webp(data);
        }
        throw notAnImage();
    }

    private static ImageInfo png(byte[] data) {
        // The IHDR chunk comes first: length (4), "IHDR", width (4), height (4).
        if (data.length < 24 || !ascii(data, 12, "IHDR")) {
            throw unreadable();
        }
        return info("image/png", "png", int32(data, 16), int32(data, 20));
    }

    private static ImageInfo jpeg(byte[] data) {
        int i = 2;
        while (i + 3 < data.length) {
            if ((data[i] & 0xFF) != 0xFF) {
                throw unreadable();
            }
            int marker = data[i + 1] & 0xFF;
            if (marker == 0xFF) { // fill byte
                i++;
                continue;
            }
            if (marker == 0xD8 || marker == 0x01 || (marker >= 0xD0 && marker <= 0xD7)) { // no length
                i += 2;
                continue;
            }
            if (marker == 0xD9 || marker == 0xDA) { // end of image, or image data before any size
                break;
            }
            int length = uint16(data, i + 2);
            boolean startOfFrame = marker >= 0xC0 && marker <= 0xCF && marker != 0xC4 && marker != 0xC8 && marker != 0xCC;
            if (startOfFrame) {
                if (i + 8 >= data.length) {
                    break;
                }
                // length (2), precision (1), height (2), width (2)
                return info("image/jpeg", "jpg", uint16(data, i + 7), uint16(data, i + 5));
            }
            if (length < 2) {
                throw unreadable();
            }
            i += 2 + length;
        }
        throw unreadable();
    }

    private static ImageInfo webp(byte[] data) {
        if (data.length < 30) {
            throw unreadable();
        }
        if (ascii(data, 12, "VP8X")) {
            // flags (1), reserved (3), canvas width - 1 (3), canvas height - 1 (3)
            return info("image/webp", "webp", uint24(data, 24) + 1, uint24(data, 27) + 1);
        }
        if (ascii(data, 12, "VP8L")) {
            if ((data[20] & 0xFF) != 0x2F) {
                throw unreadable();
            }
            int bits = (data[21] & 0xFF) | (data[22] & 0xFF) << 8 | (data[23] & 0xFF) << 16 | (data[24] & 0xFF) << 24;
            return info("image/webp", "webp", (bits & 0x3FFF) + 1, ((bits >> 14) & 0x3FFF) + 1);
        }
        if (ascii(data, 12, "VP8 ")) {
            // frame tag (3), start code 9D 01 2A, then 14-bit width and height
            if ((data[23] & 0xFF) != 0x9D || (data[24] & 0xFF) != 0x01 || (data[25] & 0xFF) != 0x2A) {
                throw unreadable();
            }
            return info("image/webp", "webp", uint16le(data, 26) & 0x3FFF, uint16le(data, 28) & 0x3FFF);
        }
        throw unreadable();
    }

    private static ImageInfo info(String contentType, String extension, long width, long height) {
        if (width < 1 || height < 1 || width > Integer.MAX_VALUE || height > Integer.MAX_VALUE) {
            throw unreadable();
        }
        return new ImageInfo(contentType, extension, (int) width, (int) height);
    }

    private static boolean startsWith(byte[] data, byte[] prefix) {
        for (int i = 0; i < prefix.length; i++) {
            if (data[i] != prefix[i]) {
                return false;
            }
        }
        return true;
    }

    private static boolean ascii(byte[] data, int offset, String text) {
        if (offset + text.length() > data.length) {
            return false;
        }
        for (int i = 0; i < text.length(); i++) {
            if (data[offset + i] != (byte) text.charAt(i)) {
                return false;
            }
        }
        return true;
    }

    private static long int32(byte[] data, int offset) {
        return ((long) (data[offset] & 0xFF) << 24) | (data[offset + 1] & 0xFF) << 16
                | (data[offset + 2] & 0xFF) << 8 | (data[offset + 3] & 0xFF);
    }

    private static int uint16(byte[] data, int offset) {
        return (data[offset] & 0xFF) << 8 | (data[offset + 1] & 0xFF);
    }

    private static int uint16le(byte[] data, int offset) {
        return (data[offset] & 0xFF) | (data[offset + 1] & 0xFF) << 8;
    }

    private static int uint24(byte[] data, int offset) {
        return (data[offset] & 0xFF) | (data[offset + 1] & 0xFF) << 8 | (data[offset + 2] & 0xFF) << 16;
    }

    private static BadRequestException notAnImage() {
        return new BadRequestException("Upload a PNG, JPEG or WebP image");
    }

    private static BadRequestException unreadable() {
        return new BadRequestException("That image file looks damaged; try saving it again as PNG or JPEG");
    }
}
