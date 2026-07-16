package com.souqsayarat.listing.application.port;

import java.io.IOException;
import java.io.InputStream;

public interface ImageUpload {

    /**
     * Reports whether the upload contains no bytes.
     *
     * @return {@code true} when empty
     */
    boolean isEmpty();

    /**
     * Returns the declared image media type.
     *
     * @return content type, or {@code null} when unspecified
     */
    String contentType();

    /**
     * Returns the upload length in bytes.
     *
     * @return byte length
     */
    long size();

    /**
     * Opens a stream from which the upload can be stored.
     *
     * @return readable upload stream
     * @throws IOException when the underlying source cannot be opened
     */
    InputStream openStream() throws IOException;
}
