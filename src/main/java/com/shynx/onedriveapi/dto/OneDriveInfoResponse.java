package com.shynx.onedriveapi.dto;

public record OneDriveInfoResponse(String id, String driveType, Owner owner, Quota quota) {
    public record Owner(User user) {
    }

    public record User(String displayName, String id) {
    }

    public record Quota(Long total, Long used, Long remaining, String state) {
    }
}