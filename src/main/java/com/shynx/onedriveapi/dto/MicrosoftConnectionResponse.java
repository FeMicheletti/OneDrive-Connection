package com.shynx.onedriveapi.dto;

public record MicrosoftConnectionResponse(
    boolean connected,
    String message
) { }