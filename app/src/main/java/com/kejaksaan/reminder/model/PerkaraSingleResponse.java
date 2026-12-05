package com.kejaksaan.reminder.model;

import com.google.gson.annotations.SerializedName;

/**
 * Wrapper untuk respons GET /api/perkara/{id}.
 */
public class PerkaraSingleResponse {

    @SerializedName("success")
    private boolean success;

    @SerializedName("message")
    private String message;

    @SerializedName("data")
    private Perkara data;

    public boolean isSuccess() { return success; }
    public String getMessage() { return message; }
    public Perkara getData() { return data; }
}
