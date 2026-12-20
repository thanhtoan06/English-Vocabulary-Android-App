package com.example.englishvocabularyapp.utils;

public final class Constants {

    private Constants() {
    }

    public static final String COLLECTION_USERS = "users";
    public static final String COLLECTION_TOPICS = "topics";
    public static final String COLLECTION_WORDS = "words";
    public static final String COLLECTION_DAILY_STATS = "daily_stats";
    public static final String COLLECTION_FAVORITES = "favorites";
    public static final String COLLECTION_DAILY_ACTIVE_EVENTS = "daily_active_user_events";
    public static final String COLLECTION_EXAM_CHECKPOINTS = "exam_checkpoints";

    public static final String ROLE_USER = "user";
    public static final String ROLE_ADMIN = "admin";

    public static final String FIELD_UID = "uid";
    public static final String FIELD_EMAIL = "email";
    public static final String FIELD_USERNAME = "username";
    public static final String FIELD_FULL_NAME = "fullName";
    public static final String FIELD_ROLE = "role";
    public static final String FIELD_AVATAR_BASE64 = "avatarBase64";
    public static final String FIELD_DAILY_GOAL_MINUTES = "dailyGoalMinutes";
    public static final String FIELD_LOCKED = "locked";

    public static final int DEFAULT_DAILY_GOAL_MINUTES = 15;
    public static final int AVATAR_MAX_SIZE_PX = 200;
    public static final int AVATAR_JPEG_QUALITY = 70;
}
