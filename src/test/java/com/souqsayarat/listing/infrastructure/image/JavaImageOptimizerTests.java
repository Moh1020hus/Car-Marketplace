package com.souqsayarat.listing.infrastructure.image;

import com.souqsayarat.listing.application.port.ImageUpload;
import com.souqsayarat.shared.error.ApplicationException;
import com.souqsayarat.shared.error.ErrorType;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JavaImageOptimizerTests {

    /**
     * Verifies that large JPEG files are resized proportionally and stored with fewer bytes.
     *
     * @throws IOException when the test image cannot be encoded or decoded
     */
    @Test
    void resizesAndCompressesLargeJpeg() throws IOException {
        BufferedImage source = gradientImage(2400, 1600, BufferedImage.TYPE_INT_RGB);
        byte[] original = encode(source, "jpeg");
        JavaImageOptimizer optimizer = optimizer(40_000_000);

        ImageUpload optimized = optimizer.optimize(new BytesUpload(original, "image/jpeg"));
        BufferedImage decoded = ImageIO.read(optimized.openStream());

        assertThat(optimized.contentType()).isEqualTo("image/jpeg");
        assertThat(decoded.getWidth()).isEqualTo(800);
        assertThat(decoded.getHeight()).isEqualTo(533);
        assertThat(optimized.size()).isLessThan(original.length);
    }

    /**
     * Verifies that transparent PNG files retain transparency while oversized dimensions shrink.
     *
     * @throws IOException when the test image cannot be encoded or decoded
     */
    @Test
    void preservesTransparencyForPng() throws IOException {
        BufferedImage source = new BufferedImage(1200, 1200, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = source.createGraphics();
        try {
            graphics.setColor(new Color(255, 0, 0, 128));
            graphics.fillOval(100, 100, 1000, 1000);
        } finally {
            graphics.dispose();
        }

        ImageUpload optimized = optimizer(40_000_000)
                .optimize(new BytesUpload(encode(source, "png"), "image/png"));
        BufferedImage decoded = ImageIO.read(optimized.openStream());

        assertThat(optimized.contentType()).isEqualTo("image/png");
        assertThat(decoded.getWidth()).isEqualTo(600);
        assertThat(decoded.getHeight()).isEqualTo(600);
        assertThat(decoded.getColorModel().hasAlpha()).isTrue();
    }

    /**
     * Verifies that opaque PNG photographs can use smaller JPEG output.
     *
     * @throws IOException when the test image cannot be encoded
     */
    @Test
    void convertsOpaquePngToCompressedJpeg() throws IOException {
        BufferedImage source = gradientImage(1200, 800, BufferedImage.TYPE_INT_RGB);

        ImageUpload optimized = optimizer(40_000_000)
                .optimize(new BytesUpload(encode(source, "png"), "image/png"));

        assertThat(optimized.contentType()).isEqualTo("image/jpeg");
        assertThat(optimized.size()).isLessThan(encode(source, "png").length);
    }

    /**
     * Verifies that already-compressed WebP bytes pass through without lossy re-encoding.
     *
     * @throws IOException when optimized bytes cannot be read
     */
    @Test
    void leavesWebpBytesUnchanged() throws IOException {
        // Minimal valid WebP container header: "RIFF" + payload size + "WEBP".
        byte[] webp = new byte[]{'R', 'I', 'F', 'F', 12, 0, 0, 0, 'W', 'E', 'B', 'P', 1, 2, 3, 4};

        ImageUpload optimized = optimizer(40_000_000)
                .optimize(new BytesUpload(webp, "image/webp"));

        assertThat(optimized.contentType()).isEqualTo("image/webp");
        assertThat(optimized.openStream().readAllBytes()).containsExactly(webp);
    }

    /**
     * Verifies that non-WebP bytes declared as WebP are rejected instead of stored verbatim.
     */
    @Test
    void rejectsBytesWithoutWebpSignature() {
        assertThatThrownBy(() -> optimizer(40_000_000)
                .optimize(new BytesUpload("<html>not an image</html>".getBytes(), "image/webp")))
                .isInstanceOfSatisfying(ApplicationException.class, exception -> {
                    assertThat(exception.type()).isEqualTo(ErrorType.BAD_REQUEST);
                    assertThat(exception.getMessage()).isEqualTo("Image content does not match declared type");
                });
    }

    /**
     * Verifies that disabling optimization still blocks bytes whose signature contradicts the declared type.
     */
    @Test
    void verifiesFileSignatureWhenOptimizationDisabled() {
        JavaImageOptimizer disabled = new JavaImageOptimizer(new ImageOptimizationProperties(
                false, 800, 600, 0.70f, 40_000_000));

        assertThatThrownBy(() -> disabled.optimize(
                new BytesUpload("<html>not an image</html>".getBytes(), "image/jpeg")))
                .isInstanceOfSatisfying(ApplicationException.class, exception -> {
                    assertThat(exception.type()).isEqualTo(ErrorType.BAD_REQUEST);
                    assertThat(exception.getMessage()).isEqualTo("Image content does not match declared type");
                });
    }

    /**
     * Verifies that malformed bytes cannot be stored by declaring an allowed image media type.
     */
    @Test
    void rejectsMalformedImageBytes() {
        JavaImageOptimizer optimizer = optimizer(40_000_000);

        assertThatThrownBy(() -> optimizer.optimize(
                new BytesUpload("not-an-image".getBytes(), "image/jpeg")))
                .isInstanceOfSatisfying(ApplicationException.class, exception -> {
                    assertThat(exception.type()).isEqualTo(ErrorType.BAD_REQUEST);
                    assertThat(exception.getMessage()).isEqualTo("Invalid image data");
                });
    }

    /**
     * Verifies that encoded images exceeding the configured pixel-safety limit are rejected before decoding.
     *
     * @throws IOException when the test image cannot be encoded
     */
    @Test
    void rejectsExcessivePixelDimensions() throws IOException {
        byte[] image = encode(gradientImage(100, 100, BufferedImage.TYPE_INT_RGB), "jpeg");

        assertThatThrownBy(() -> optimizer(5_000)
                .optimize(new BytesUpload(image, "image/jpeg")))
                .isInstanceOfSatisfying(ApplicationException.class, exception -> {
                    assertThat(exception.type()).isEqualTo(ErrorType.BAD_REQUEST);
                    assertThat(exception.getMessage()).isEqualTo("Image dimensions are too large");
                });
    }

    /**
     * Creates an optimizer with deterministic dimensions and quality for tests.
     *
     * @param maxPixels pixel-safety limit
     * @return configured optimizer
     */
    private JavaImageOptimizer optimizer(long maxPixels) {
        return new JavaImageOptimizer(new ImageOptimizationProperties(
                true, 800, 600, 0.70f, maxPixels));
    }

    /**
     * Creates a non-uniform image that exercises real compression rather than a single-color shortcut.
     *
     * @param width image width
     * @param height image height
     * @param type buffered-image type
     * @return generated image
     */
    private BufferedImage gradientImage(int width, int height, int type) {
        BufferedImage image = new BufferedImage(width, height, type);
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int red = x * 255 / Math.max(1, width - 1);
                int green = y * 255 / Math.max(1, height - 1);
                int blue = (x + y) % 256;
                image.setRGB(x, y, new Color(red, green, blue).getRGB());
            }
        }
        return image;
    }

    /**
     * Encodes a test image using a Java ImageIO writer.
     *
     * @param image source image
     * @param format target format name
     * @return encoded bytes
     * @throws IOException when encoding fails
     */
    private byte[] encode(BufferedImage image, String format) throws IOException {
        try (ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            assertThat(ImageIO.write(image, format, output)).isTrue();
            return output.toByteArray();
        }
    }

    private static final class BytesUpload implements ImageUpload {

        private final byte[] bytes;
        private final String contentType;

        /**
         * Creates an in-memory upload fixture.
         *
         * @param bytes encoded image bytes
         * @param contentType declared media type
         */
        private BytesUpload(byte[] bytes, String contentType) {
            this.bytes = Arrays.copyOf(bytes, bytes.length);
            this.contentType = contentType;
        }

        /**
         * Reports whether the fixture contains no bytes.
         *
         * @return {@code true} when empty
         */
        @Override
        public boolean isEmpty() {
            return bytes.length == 0;
        }

        /**
         * Returns the fixture's declared media type.
         *
         * @return content type
         */
        @Override
        public String contentType() {
            return contentType;
        }

        /**
         * Returns the fixture byte length.
         *
         * @return byte length
         */
        @Override
        public long size() {
            return bytes.length;
        }

        /**
         * Opens a fresh stream over fixture bytes.
         *
         * @return readable byte stream
         */
        @Override
        public InputStream openStream() {
            return new ByteArrayInputStream(bytes);
        }
    }
}
