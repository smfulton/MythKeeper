package com.seanfulton.MythKeeper.common.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;

import com.seanfulton.MythKeeper.common.exception.BadRequestException;

class ImageInspectorTest {

    static byte[] realImage(String format, int width, int height) throws IOException {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, format, out);
        return out.toByteArray();
    }

    @Test
    void png() throws IOException {
        assertEquals(new ImageInfo("image/png", "png", 300, 200), ImageInspector.inspect(realImage("png", 300, 200)));
    }

    @Test
    void jpeg_withHeadersBeforeTheSize() throws IOException {
        // ImageIO writes a JFIF APP0 segment and quantization tables before the frame size.
        assertEquals(new ImageInfo("image/jpeg", "jpg", 640, 480), ImageInspector.inspect(realImage("jpg", 640, 480)));
    }

    @Test
    void webp_extended() {
        byte[] data = webpHeader("VP8X");
        data[24] = (byte) 0xFF; data[25] = 0x03; // width - 1 = 1023
        data[27] = (byte) 0xFF; data[28] = 0x01; // height - 1 = 511
        assertEquals(new ImageInfo("image/webp", "webp", 1024, 512), ImageInspector.inspect(data));
    }

    @Test
    void webp_lossless() {
        byte[] data = webpHeader("VP8L");
        data[20] = 0x2F;
        int bits = (800 - 1) | (600 - 1) << 14;
        data[21] = (byte) bits; data[22] = (byte) (bits >> 8); data[23] = (byte) (bits >> 16); data[24] = (byte) (bits >> 24);
        assertEquals(new ImageInfo("image/webp", "webp", 800, 600), ImageInspector.inspect(data));
    }

    @Test
    void webp_lossy() {
        byte[] data = webpHeader("VP8 ");
        data[23] = (byte) 0x9D; data[24] = 0x01; data[25] = 0x2A;
        data[26] = (byte) (1920 & 0xFF); data[27] = (byte) (1920 >> 8);
        data[28] = (byte) (1080 & 0xFF); data[29] = (byte) (1080 >> 8);
        assertEquals(new ImageInfo("image/webp", "webp", 1920, 1080), ImageInspector.inspect(data));
    }

    @Test
    void notImages_areBadRequests() throws IOException {
        assertThrows(BadRequestException.class, () -> ImageInspector.inspect(null));
        assertThrows(BadRequestException.class, () -> ImageInspector.inspect(new byte[0]));
        assertThrows(BadRequestException.class,
                () -> ImageInspector.inspect("<svg xmlns='http://www.w3.org/2000/svg'></svg>".getBytes(StandardCharsets.UTF_8)));
        // A GIF is an image, but not one of the accepted types.
        assertThrows(BadRequestException.class, () -> ImageInspector.inspect(realImage("gif", 10, 10)));
        // A PNG cut short before its size.
        assertThrows(BadRequestException.class, () -> ImageInspector.inspect(Arrays.copyOf(realImage("png", 10, 10), 18)));
        // A JPEG with no frame header.
        assertThrows(BadRequestException.class, () -> ImageInspector.inspect(new byte[] {
                (byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xD9, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0}));
        // A WebP with an unknown chunk.
        assertThrows(BadRequestException.class, () -> ImageInspector.inspect(webpHeader("ABCD")));
    }

    @Test
    void fileNameIsIgnored_onlyBytesCount() throws IOException {
        // Same bytes as a PNG whatever the client called it: the inspector never sees the name.
        assertEquals("image/png", ImageInspector.inspect(realImage("png", 5, 5)).contentType());
    }

    private static byte[] webpHeader(String chunk) {
        byte[] data = new byte[40];
        System.arraycopy("RIFF".getBytes(StandardCharsets.US_ASCII), 0, data, 0, 4);
        System.arraycopy("WEBP".getBytes(StandardCharsets.US_ASCII), 0, data, 8, 4);
        System.arraycopy(chunk.getBytes(StandardCharsets.US_ASCII), 0, data, 12, 4);
        return data;
    }
}
