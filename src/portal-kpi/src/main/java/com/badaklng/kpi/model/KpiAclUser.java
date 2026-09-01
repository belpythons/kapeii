package com.badaklng.kpi.model;

import java.util.LinkedHashMap;
import java.util.Map;

/** A row of KPI_ACL_USER_T — the accounts table used by authentication. */
public class KpiAclUser {

    private String username;
    private String displayName;
    private String authMode;
    private String passwordHash;
    private String legacyHash;
    private String ldapUid;
    private String isAdmin;
    private String active;
    private String uploadFolder;
    private String notes;
    private String createdBy;
    private String createdDate;
    private String updatedBy;
    private String updatedDate;

    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("username", username);
        m.put("display_name", displayName);
        m.put("auth_mode", authMode);
        m.put("password_hash", passwordHash);
        m.put("legacy_hash", legacyHash);
        m.put("ldap_uid", ldapUid);
        m.put("is_admin", isAdmin);
        m.put("active", active);
        m.put("upload_folder", uploadFolder);
        m.put("notes", notes);
        m.put("created_by", createdBy);
        m.put("created_date", createdDate);
        m.put("updated_by", updatedBy);
        m.put("updated_date", updatedDate);
        return m;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getDisplayName() {
        return displayName;
    }

    public void setDisplayName(String displayName) {
        this.displayName = displayName;
    }

    public String getAuthMode() {
        return authMode;
    }

    public void setAuthMode(String authMode) {
        this.authMode = authMode;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public String getLegacyHash() {
        return legacyHash;
    }

    public void setLegacyHash(String legacyHash) {
        this.legacyHash = legacyHash;
    }

    public String getLdapUid() {
        return ldapUid;
    }

    public void setLdapUid(String ldapUid) {
        this.ldapUid = ldapUid;
    }

    public String getIsAdmin() {
        return isAdmin;
    }

    public void setIsAdmin(String isAdmin) {
        this.isAdmin = isAdmin;
    }

    public String getActive() {
        return active;
    }

    public void setActive(String active) {
        this.active = active;
    }

    public String getUploadFolder() {
        return uploadFolder;
    }

    public void setUploadFolder(String uploadFolder) {
        this.uploadFolder = uploadFolder;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(String createdBy) {
        this.createdBy = createdBy;
    }

    public String getCreatedDate() {
        return createdDate;
    }

    public void setCreatedDate(String createdDate) {
        this.createdDate = createdDate;
    }

    public String getUpdatedBy() {
        return updatedBy;
    }

    public void setUpdatedBy(String updatedBy) {
        this.updatedBy = updatedBy;
    }

    public String getUpdatedDate() {
        return updatedDate;
    }

    public void setUpdatedDate(String updatedDate) {
        this.updatedDate = updatedDate;
    }
}
