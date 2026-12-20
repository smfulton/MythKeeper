package com.seanfulton.MythKeeper.campaign.image;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Duration;

import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.multipart.MultipartFile;

/** A token's or handout's picture on its way to a browser. */
public record ImageFile(Resource resource, String contentType, long sizeBytes) {

    /** An uploaded file's bytes; its name is never used. */
    public static byte[] bytes(MultipartFile file) {
        try {
            return file.getBytes();
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    /** It never changes (a new picture has a new address), so the browser may keep it. */
    public ResponseEntity<Resource> toResponse() {
        return toResponse("token");
    }

    /** {@code name}: what a saved picture is called, never the uploaded file's own name. */
    public ResponseEntity<Resource> toResponse(String name) {
        MediaType type = MediaType.parseMediaType(contentType);
        return ResponseEntity.ok()
                .contentType(type)
                .contentLength(sizeBytes)
                .cacheControl(CacheControl.maxAge(Duration.ofDays(7)).cachePrivate())
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.inline().filename(name + "." + type.getSubtype()).build().toString())
                .header("X-Content-Type-Options", "nosniff")
                .body(resource);
    }
}
