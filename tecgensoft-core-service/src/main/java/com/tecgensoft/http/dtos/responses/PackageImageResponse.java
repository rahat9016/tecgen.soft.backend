package com.tecgensoft.http.dtos.responses;

/**
 * key: storage key, pass it in removeImages to delete the image.
 * url: viewable URL (may be time-limited, may be null if storage has no public URL).
 */
public record PackageImageResponse(String key, String url) {
}
