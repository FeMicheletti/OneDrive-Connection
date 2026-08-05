package com.shynx.onedriveapi.util;

import org.springframework.web.util.UriUtils;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.stream.Collectors;

public final class OneDrivePathUtils {

    private OneDrivePathUtils() {
    }

    public static String normalize(String path) {
        if (path == null || path.isBlank()) throw new IllegalArgumentException("O caminho do arquivo é obrigatório.");

        String normalized = path.trim().replace("\\", "/");

        while (normalized.startsWith("/")) {
            normalized = normalized.substring(1);
        }

        while (normalized.endsWith("/")) {
            normalized = normalized.substring(
                    0,
                    normalized.length() - 1
            );
        }

        if (normalized.isBlank()) throw new IllegalArgumentException("O caminho do arquivo é inválido.");

        boolean containsInvalidSegment = Arrays.stream(normalized.split("/")).anyMatch(segment ->
			segment.isBlank() || segment.equals(".") || segment.equals("..")
		);

        if (containsInvalidSegment) throw new IllegalArgumentException("O caminho contém segmentos inválidos.");

        return normalized;
    }

    public static String resolveInsideRoot(
            String rootFolder,
            String path
    ) {
        String normalizedRoot = normalize(rootFolder);
        String normalizedPath = normalize(path);

        /*
         * Evita que um consumidor envie "api-onedrive/arquivo.png"
         * e gere "api-onedrive/api-onedrive/arquivo.png".
         */
        if (
                normalizedPath.equals(normalizedRoot)
                        || normalizedPath.startsWith(
                                normalizedRoot + "/"
                        )
        ) {
            throw new IllegalArgumentException(
                    "Informe somente o caminho relativo. "
                            + "A pasta raiz é adicionada automaticamente."
            );
        }

        return normalizedRoot + "/" + normalizedPath;
    }

    public static String encode(String path) {
        return Arrays.stream(normalize(path).split("/"))
                .map(segment -> UriUtils.encodePathSegment(
                        segment,
                        StandardCharsets.UTF_8
                ))
                .collect(Collectors.joining("/"));
    }
}