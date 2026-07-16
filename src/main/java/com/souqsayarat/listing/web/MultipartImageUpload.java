package com.souqsayarat.listing.web;

import com.souqsayarat.listing.application.port.ImageUpload;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;

final class MultipartImageUpload implements ImageUpload {

    private final MultipartFile file;

    /**
     * Wraps Spring's multipart representation behind the application upload interface.
     *
     * @param file multipart file supplied by Spring MVC
     */
    MultipartImageUpload(MultipartFile file) {
        this.file = file;
    }

    /**
     * Reports whether the wrapped multipart file contains no data.
     *
     * @return {@code true} when the upload is empty
     */
    @Override
    public boolean isEmpty() {
        return file.isEmpty();
    }

    /**
     * Returns the media type reported by the multipart request.
     *
     * @return content type, or {@code null} when the client omitted it
     */
    @Override
    public String contentType() {
        return file.getContentType();
    }

    /**
     * Returns the upload size in bytes.
     *
     * @return byte length
     */
    @Override
    public long size() {
        return file.getSize();
    }

    /**
     * Opens the multipart file stream for synchronous storage.
     *
     * @return readable upload stream
     * @throws IOException when Spring cannot open the multipart content
     */
    @Override
    public InputStream openStream() throws IOException {
        return file.getInputStream();
    }
}
