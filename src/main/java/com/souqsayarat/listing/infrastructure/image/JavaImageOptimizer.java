package com.souqsayarat.listing.infrastructure.image;

import com.souqsayarat.listing.application.port.ImageOptimizer;
import com.souqsayarat.listing.application.port.ImageUpload;
import com.souqsayarat.shared.error.ApplicationException;
import com.souqsayarat.shared.error.ErrorType;
import org.springframework.stereotype.Service;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.ImageOutputStream;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Iterator;
import java.util.Locale;
import java.util.Set;

@Service
public class JavaImageOptimizer implements ImageOptimizer {

    private static final String JPEG = "image/jpeg";
    private static final String PNG = "image/png";
    private static final String WEBP = "image/webp";
    private static final Set<String> SUPPORTED_CONTENT_TYPES = Set.of(JPEG, PNG, WEBP);

    private final ImageOptimizationProperties properties;

    /**
     * Creates the optimizer with configurable dimensions, quality, and pixel-safety limits.
     *
     * @param properties image optimization settings
     */
    public JavaImageOptimizer(ImageOptimizationProperties properties) {
        this.properties = properties;
    }

    /**
     * Validates image bytes, reduces oversized dimensions, and compresses supported raster formats.
     *
     * @param image original image upload
     * @return optimized in-memory upload
     */
    @Override
    public ImageUpload optimize(ImageUpload image) {
        validateUpload(image);
        byte[] originalBytes = readBytes(image);
        String originalContentType = image.contentType();

        if (!properties.enabled() || WEBP.equals(originalContentType)) {
            verifyMagicBytes(originalBytes, originalContentType);
            return new ByteArrayImageUpload(originalBytes, originalContentType);
        }

        DecodedImage decoded = decode(originalBytes, originalContentType);
        ResizeResult resizeResult = resize(decoded.image());
        String optimizedContentType = outputContentType(originalContentType, resizeResult.image());
        byte[] optimizedBytes = encode(resizeResult.image(), optimizedContentType);

        if (!resizeResult.resized() && optimizedBytes.length >= originalBytes.length) {
            return new ByteArrayImageUpload(originalBytes, originalContentType);
        }
        return new ByteArrayImageUpload(optimizedBytes, optimizedContentType);
    }

    /**
     * Rejects empty uploads and media types outside the supported image set.
     *
     * @param image upload to validate
     */
    private void validateUpload(ImageUpload image) {
        if (image == null || image.isEmpty()) {
            throw badRequest("File is empty");
        }
        if (!SUPPORTED_CONTENT_TYPES.contains(image.contentType())) {
            throw badRequest("Unsupported image type; allowed: " + SUPPORTED_CONTENT_TYPES);
        }
    }

    /**
     * Reads the upload into bounded request memory before decoding or storage.
     *
     * @param image upload source
     * @return original bytes
     */
    private byte[] readBytes(ImageUpload image) {
        try (InputStream inputStream = image.openStream()) {
            byte[] bytes = inputStream.readAllBytes();
            if (bytes.length == 0) {
                throw badRequest("File is empty");
            }
            return bytes;
        } catch (IOException exception) {
            throw badRequest("Could not read image");
        }
    }

    /**
     * Decodes an image after verifying its format and rejecting excessive pixel dimensions.
     *
     * @param bytes encoded image bytes
     * @param declaredContentType client-declared media type
     * @return decoded image and normalized format name
     */
    private DecodedImage decode(byte[] bytes, String declaredContentType) {
        try (ImageInputStream input = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            if (input == null) {
                throw badRequest("Invalid image data");
            }
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                throw badRequest("Invalid image data");
            }

            ImageReader reader = readers.next();
            try {
                reader.setInput(input, true, true);
                String formatName = reader.getFormatName().toLowerCase(Locale.ROOT);
                verifyDeclaredType(formatName, declaredContentType);
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if ((long) width * height > properties.maxPixels()) {
                    throw badRequest("Image dimensions are too large");
                }
                BufferedImage decoded = reader.read(0);
                if (decoded == null) {
                    throw badRequest("Invalid image data");
                }
                return new DecodedImage(decoded, formatName);
            } finally {
                reader.dispose();
            }
        } catch (IOException exception) {
            throw badRequest("Invalid image data");
        }
    }

    /**
     * Rejects bytes whose file signature does not match the declared media type on paths
     * that store the upload without decoding it (WebP passthrough, optimization disabled).
     *
     * @param bytes encoded upload bytes
     * @param declaredContentType client-declared media type
     */
    private void verifyMagicBytes(byte[] bytes, String declaredContentType) {
        boolean matches = switch (declaredContentType) {
            case JPEG -> startsWith(bytes, 0, 0xFF, 0xD8, 0xFF);
            case PNG -> startsWith(bytes, 0, 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A);
            case WEBP -> startsWith(bytes, 0, 'R', 'I', 'F', 'F') && startsWith(bytes, 8, 'W', 'E', 'B', 'P');
            default -> false;
        };
        if (!matches) {
            throw badRequest("Image content does not match declared type");
        }
    }

    /**
     * Compares upload bytes against an expected file signature at a given offset.
     *
     * @param bytes upload bytes
     * @param offset position where the signature must appear
     * @param signature expected unsigned byte values
     * @return {@code true} when every signature byte matches
     */
    private boolean startsWith(byte[] bytes, int offset, int... signature) {
        if (bytes.length < offset + signature.length) {
            return false;
        }
        for (int i = 0; i < signature.length; i++) {
            if ((bytes[offset + i] & 0xFF) != signature[i]) {
                return false;
            }
        }
        return true;
    }

    /**
     * Ensures encoded bytes match the media type declared by the multipart request.
     *
     * @param formatName decoder-reported format name
     * @param declaredContentType declared media type
     */
    private void verifyDeclaredType(String formatName, String declaredContentType) {
        boolean matches = JPEG.equals(declaredContentType)
                ? formatName.equals("jpeg") || formatName.equals("jpg")
                : PNG.equals(declaredContentType) && formatName.equals("png");
        if (!matches) {
            throw badRequest("Image content does not match declared type");
        }
    }

    /**
     * Resizes an image to fit within configured dimensions while preserving its aspect ratio.
     *
     * @param source decoded source image
     * @return resized image and whether dimensions changed
     */
    private ResizeResult resize(BufferedImage source) {
        double scale = Math.min(1.0, Math.min(
                properties.maxWidth() / (double) source.getWidth(),
                properties.maxHeight() / (double) source.getHeight()));
        if (scale >= 1.0) {
            return new ResizeResult(source, false);
        }

        int width = Math.max(1, (int) Math.round(source.getWidth() * scale));
        int height = Math.max(1, (int) Math.round(source.getHeight() * scale));
        boolean alpha = source.getColorModel().hasAlpha();
        BufferedImage resized = new BufferedImage(
                width, height, alpha ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = resized.createGraphics();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            graphics.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            if (!alpha) {
                graphics.setColor(Color.WHITE);
                graphics.fillRect(0, 0, width, height);
            }
            graphics.drawImage(source, 0, 0, width, height, null);
        } finally {
            graphics.dispose();
        }
        return new ResizeResult(resized, true);
    }

    /**
     * Chooses lossless PNG for transparency and compressed JPEG for photographic opaque images.
     *
     * @param originalContentType original media type
     * @param image processed image
     * @return output media type
     */
    private String outputContentType(String originalContentType, BufferedImage image) {
        if (PNG.equals(originalContentType) && image.getColorModel().hasAlpha()) {
            return PNG;
        }
        return JPEG;
    }

    /**
     * Encodes a processed image using lossless PNG or configured-quality JPEG output.
     *
     * @param image processed image
     * @param contentType output media type
     * @return encoded bytes
     */
    private byte[] encode(BufferedImage image, String contentType) {
        return PNG.equals(contentType) ? encodePng(image) : encodeJpeg(image);
    }

    /**
     * Encodes an image with Java's lossless PNG writer.
     *
     * @param image processed image
     * @return PNG bytes
     */
    private byte[] encodePng(BufferedImage image) {
        try (ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            if (!ImageIO.write(image, "png", output)) {
                throw badRequest("PNG encoder is unavailable");
            }
            return output.toByteArray();
        } catch (IOException exception) {
            throw badRequest("Could not encode image");
        }
    }

    /**
     * Encodes an image using the configured explicit JPEG compression quality.
     *
     * @param image processed opaque image
     * @return JPEG bytes
     */
    private byte[] encodeJpeg(BufferedImage image) {
        Iterator<ImageWriter> writers = ImageIO.getImageWritersByFormatName("jpeg");
        if (!writers.hasNext()) {
            throw badRequest("JPEG encoder is unavailable");
        }
        ImageWriter writer = writers.next();
        try (ByteArrayOutputStream output = new ByteArrayOutputStream();
             ImageOutputStream imageOutput = ImageIO.createImageOutputStream(output)) {
            writer.setOutput(imageOutput);
            ImageWriteParam parameters = writer.getDefaultWriteParam();
            parameters.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            parameters.setCompressionQuality(properties.jpegQuality());
            writer.write(null, new IIOImage(image, null, null), parameters);
            imageOutput.flush();
            return output.toByteArray();
        } catch (IOException exception) {
            throw badRequest("Could not encode image");
        } finally {
            writer.dispose();
        }
    }

    /**
     * Creates a consistent client-safe image validation failure.
     *
     * @param message safe failure description
     * @return bad-request application exception
     */
    private ApplicationException badRequest(String message) {
        return new ApplicationException(ErrorType.BAD_REQUEST, message);
    }

    private record DecodedImage(BufferedImage image, String formatName) {
    }

    private record ResizeResult(BufferedImage image, boolean resized) {
    }

    private static final class ByteArrayImageUpload implements ImageUpload {

        private final byte[] bytes;
        private final String contentType;

        /**
         * Creates an immutable in-memory image upload result.
         *
         * @param bytes optimized bytes
         * @param contentType optimized media type
         */
        private ByteArrayImageUpload(byte[] bytes, String contentType) {
            this.bytes = bytes.clone();
            this.contentType = contentType;
        }

        /**
         * Reports whether optimization produced no bytes.
         *
         * @return {@code true} when empty
         */
        @Override
        public boolean isEmpty() {
            return bytes.length == 0;
        }

        /**
         * Returns the optimized image media type.
         *
         * @return optimized content type
         */
        @Override
        public String contentType() {
            return contentType;
        }

        /**
         * Returns the optimized byte length.
         *
         * @return optimized size
         */
        @Override
        public long size() {
            return bytes.length;
        }

        /**
         * Opens a fresh stream over optimized bytes.
         *
         * @return readable optimized-image stream
         */
        @Override
        public InputStream openStream() {
            return new ByteArrayInputStream(bytes);
        }
    }
}
