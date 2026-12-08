package com.example.englishvocabularyapp.models;

import com.example.englishvocabularyapp.utils.Constants;

public class User {
    private String uid;
    private String fullName;
    private String username;
    private String phone;
    private String email;
    private String role;
    private String avatarBase64;
    private int dailyGoalMinutes;
    private int currentStreak;
    private int longestStreak;
    private boolean locked;
    private long createdAt;

    public User() {
    }

    public User(String uid, String fullName, String username, String phone, String email) {
        this.uid = uid;
        this.fullName = fullName;
        this.username = username;
        this.phone = phone;
        this.email = email;
        this.role = Constants.ROLE_USER;
        this.avatarBase64 = "";
        this.dailyGoalMinutes = Constants.DEFAULT_DAILY_GOAL_MINUTES;
        this.currentStreak = 0;
        this.longestStreak = 0;
        this.locked = false;
        this.createdAt = System.currentTimeMillis();
    }

    public String getUid() {
        return uid;
    }

    public void setUid(String uid) {
        this.uid = uid;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public String getAvatarBase64() {
        return avatarBase64;
    }

    public void setAvatarBase64(String avatarBase64) {
        this.avatarBase64 = avatarBase64;
    }

    public int getDailyGoalMinutes() {
        return dailyGoalMinutes;
    }

    public void setDailyGoalMinutes(int dailyGoalMinutes) {
        this.dailyGoalMinutes = dailyGoalMinutes;
    }

    public int getCurrentStreak() {
        return currentStreak;
    }

    public void setCurrentStreak(int currentStreak) {
        this.currentStreak = currentStreak;
    }

    public int getLongestStreak() {
        return longestStreak;
    }

    public void setLongestStreak(int longestStreak) {
        this.longestStreak = longestStreak;
    }

    public boolean isLocked() {
        return locked;
    }

    public void setLocked(boolean locked) {
        this.locked = locked;
    }

    public long getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(long createdAt) {
        this.createdAt = createdAt;
    }
}
