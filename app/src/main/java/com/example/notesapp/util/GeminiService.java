package com.example.notesapp.util;

import android.content.Context;
import android.os.AsyncTask;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

public class GeminiService {

    private static final String MODEL_NAME = "gemini-2.0-flash";
    private static final String API_KEY = "YOUR_GEMINI_API_KEY_HERE";
    private static final String ENDPOINT =
            "https://generativelanguage.googleapis.com/v1beta/models/"
                    + MODEL_NAME + ":generateContent?key=" + API_KEY;
    private static final MediaType JSON = MediaType.get("application/json; charset=utf-8");

    private final OkHttpClient client;
    private final Context context;

    public GeminiService(Context context) {
        this.context = context;
        this.client = new OkHttpClient.Builder()
                .connectTimeout(30, TimeUnit.SECONDS)
                .readTimeout(60, TimeUnit.SECONDS)
                .build();
    }

    private String generateContent(String prompt) throws Exception {
        JSONObject textPart = new JSONObject().put("text", prompt);
        JSONObject content = new JSONObject().put("parts", new JSONArray().put(textPart));
        JSONObject body = new JSONObject().put("contents", new JSONArray().put(content));

        Request request = new Request.Builder()
                .url(ENDPOINT)
                .post(RequestBody.create(body.toString(), JSON))
                .build();

        try (Response response = client.newCall(request).execute()) {
            if (!response.isSuccessful() || response.body() == null) {
                throw new IllegalStateException("Gemini HTTP " + response.code());
            }
            JSONObject json = new JSONObject(response.body().string());
            JSONArray candidates = json.optJSONArray("candidates");
            if (candidates == null || candidates.length() == 0) return "";
            JSONObject candidate = candidates.getJSONObject(0);
            JSONObject contentObj = candidate.optJSONObject("content");
            if (contentObj == null) return "";
            JSONArray parts = contentObj.optJSONArray("parts");
            if (parts == null || parts.length() == 0) return "";
            return parts.getJSONObject(0).optString("text", "");
        }
    }

    private static String stripCodeFences(String text) {
        if (text == null) return "";
        String trimmed = text.trim();
        if (trimmed.startsWith("```")) {
            int firstNewline = trimmed.indexOf('\n');
            if (firstNewline >= 0) trimmed = trimmed.substring(firstNewline + 1);
            if (trimmed.endsWith("```")) trimmed = trimmed.substring(0, trimmed.length() - 3);
        }
        return trimmed.trim();
    }

    private static List<String> parseStringArray(String raw) {
        List<String> items = new ArrayList<>();
        try {
            JSONArray array = new JSONArray(stripCodeFences(raw));
            for (int i = 0; i < array.length(); i++) {
                String item = array.optString(i, "").trim();
                if (!item.isEmpty()) items.add(item);
            }
        } catch (Exception ignored) {
        }
        return items;
    }

    public void extractActionItems(String noteContent, ActionItemCallback callback) {
        new AsyncTask<String, Void, String>() {
            @Override
            protected String doInBackground(String... params) {
                try {
                    String prompt = "Extract all action items, tasks, or things to do from this note. Return as a JSON array of strings. If none found, return empty array [].\n\nNote: " + params[0];
                    return generateContent(prompt);
                } catch (Exception e) {
                    e.printStackTrace();
                    return "[]";
                }
            }

            @Override
            protected void onPostExecute(String result) {
                callback.onResult(parseStringArray(result));
            }
        }.execute(noteContent);
    }

    public void summarizeNote(String noteContent, SummarizeCallback callback) {
        new AsyncTask<String, Void, String>() {
            @Override
            protected String doInBackground(String... params) {
                try {
                    String prompt = "Summarize this note in 2-3 concise sentences. Focus on the main point(s). Return only the summary text, no introduction or conclusion.\n\nNote: " + params[0];
                    return generateContent(prompt).trim();
                } catch (Exception e) {
                    e.printStackTrace();
                    return "Unable to summarize";
                }
            }

            @Override
            protected void onPostExecute(String result) {
                callback.onSummary(result);
            }
        }.execute(noteContent);
    }

    public void extractKeyPoints(String noteContent, KeyPointCallback callback) {
        new AsyncTask<String, Void, String>() {
            @Override
            protected String doInBackground(String... params) {
                try {
                    String prompt = "Extract the 3-5 most important key points from this note as a JSON array. Each point should be concise. If note is short, return available important information.\n\nNote: " + params[0];
                    return generateContent(prompt);
                } catch (Exception e) {
                    e.printStackTrace();
                    return "[]";
                }
            }

            @Override
            protected void onPostExecute(String result) {
                callback.onKeyPoints(parseStringArray(result));
            }
        }.execute(noteContent);
    }

    public void improveText(String noteContent, ImproveCallback callback) {
        new AsyncTask<String, Void, String>() {
            @Override
            protected String doInBackground(String... params) {
                try {
                    String prompt = "Improve and proofread this note text. Fix grammar, make it more concise and clear, but keep the original meaning. Return only the improved text, no analysis or explanation.\n\nNote: " + params[0];
                    return generateContent(prompt).trim();
                } catch (Exception e) {
                    e.printStackTrace();
                    return params[0];
                }
            }

            @Override
            protected void onPostExecute(String result) {
                callback.onImproved(result);
            }
        }.execute(noteContent);
    }

    public interface ActionItemCallback {
        void onResult(List<String> actionItems);
    }

    public interface SummarizeCallback {
        void onSummary(String summary);
    }

    public interface KeyPointCallback {
        void onKeyPoints(List<String> keyPoints);
    }

    public interface ImproveCallback {
        void onImproved(String improvedText);
    }
}
