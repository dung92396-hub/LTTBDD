package com.example.notesapp.util;

import android.content.Context;
import android.os.AsyncTask;
import android.widget.Toast;

import com.example.notesapp.BuildConfig;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

public class GeminiService {

    private static final String[] MODELS = {
            "gemini-3.1-flash-lite",
            "gemini-3.8-flash",
            "gemini-flash-lite-latest"
    };
    private static final String BASE_URL =
            "https://generativelanguage.googleapis.com/v1beta/models/";
    private static final MediaType JSON = MediaType.get("application/json; charset=utf-8");

    private final OkHttpClient client;
    private final Context context;

    public GeminiService(Context context) {
        this.context = context;
        this.client = new OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .callTimeout(40, TimeUnit.SECONDS)
                .build();
    }

    private static String apiKey() {
        return BuildConfig.GEMINI_API_KEY == null ? "" : BuildConfig.GEMINI_API_KEY.trim();
    }

    private static class RetryableException extends Exception {
        RetryableException(String message) {
            super(message);
        }
    }

    private String generateContent(String prompt, boolean jsonOutput) throws Exception {
        if (apiKey().isEmpty()) {
            throw new IllegalStateException("Chưa có Gemini API key. Thêm GEMINI_API_KEY vào local.properties");
        }

        String lastError = null;
        for (int attempt = 0; attempt < MODELS.length; attempt++) {
            if (attempt > 0) {
                try {
                    Thread.sleep(800);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
            try {
                return callModel(MODELS[attempt], prompt, jsonOutput);
            } catch (RetryableException e) {
                lastError = e.getMessage();
            }
        }
        throw new IllegalStateException(lastError == null
                ? "Gemini đang quá tải, thử lại sau"
                : lastError);
    }

    private String callModel(String model, String prompt, boolean jsonOutput) throws Exception {
        JSONObject textPart = new JSONObject().put("text", prompt);
        JSONObject content = new JSONObject().put("parts", new JSONArray().put(textPart));
        JSONObject body = new JSONObject().put("contents", new JSONArray().put(content));
        if (jsonOutput) {
            body.put("generationConfig", new JSONObject().put("responseMimeType", "application/json"));
        }

        Request request = new Request.Builder()
                .url(BASE_URL + model + ":generateContent")
                .header("x-goog-api-key", apiKey())
                .post(RequestBody.create(body.toString(), JSON))
                .build();

        try (Response response = client.newCall(request).execute()) {
            String responseBody = response.body() == null ? "" : response.body().string();
            if (!response.isSuccessful()) {
                String message = extractError(response.code(), responseBody);
                if (response.code() == 404 || response.code() == 429 || response.code() >= 500) {
                    throw new RetryableException(message);
                }
                throw new IllegalStateException(message);
            }
            return parseText(responseBody);
        } catch (IOException e) {
            throw new RetryableException("Không kết nối được Gemini: " + e.getMessage());
        }
    }

    private static String parseText(String responseBody) throws Exception {
        JSONObject json = new JSONObject(responseBody);
        JSONArray candidates = json.optJSONArray("candidates");
        if (candidates == null || candidates.length() == 0) {
            JSONObject feedback = json.optJSONObject("promptFeedback");
            String blockReason = feedback == null ? "" : feedback.optString("blockReason", "");
            if (!blockReason.isEmpty()) {
                throw new IllegalStateException("Gemini từ chối xử lý: " + blockReason);
            }
            return "";
        }
        JSONObject contentObj = candidates.getJSONObject(0).optJSONObject("content");
        if (contentObj == null) return "";
        JSONArray parts = contentObj.optJSONArray("parts");
        if (parts == null || parts.length() == 0) return "";
        return parts.getJSONObject(0).optString("text", "");
    }

    private static String extractError(int code, String body) {
        try {
            JSONObject error = new JSONObject(body).optJSONObject("error");
            if (error != null) {
                String message = error.optString("message", "");
                if (!message.isEmpty()) return "Gemini HTTP " + code + ": " + message;
            }
        } catch (Exception ignored) {
        }
        return "Gemini HTTP " + code;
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
        if (raw == null || raw.trim().isEmpty()) return items;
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

    private void showToast(String message) {
        Toast.makeText(context, message, Toast.LENGTH_LONG).show();
    }

    private abstract class AiTask extends AsyncTask<String, Void, String> {

        private final boolean jsonOutput;
        private String errorMessage;
        private AiErrorListener errorListener;

        AiTask(boolean jsonOutput) {
            this.jsonOutput = jsonOutput;
        }

        AiTask onError(AiErrorListener listener) {
            this.errorListener = listener;
            return this;
        }

        @Override
        protected String doInBackground(String... params) {
            try {
                return generateContent(params[0], jsonOutput);
            } catch (Exception e) {
                errorMessage = e.getMessage() == null ? "Không gọi được Gemini" : e.getMessage();
                return null;
            }
        }

        @Override
        protected void onPostExecute(String result) {
            if (result == null) {
                if (errorListener != null) {
                    errorListener.onError(errorMessage);
                } else {
                    showToast(errorMessage);
                }
            } else {
                deliver(result);
            }
        }

        abstract void deliver(String result);
    }

    public void extractActionItems(String noteContent, ActionItemCallback callback) {
        String prompt = "Extract all action items, tasks, or things to do from this note. Return as a JSON array of strings. If none found, return empty array [].\n\nNote: " + noteContent;
        new AiTask(true) {
            @Override
            void deliver(String result) {
                callback.onResult(parseStringArray(result));
            }
        }.execute(prompt);
    }

    public void summarizeNote(String noteContent, SummarizeCallback callback) {
        String prompt = "Summarize this note in 2-3 concise sentences. Focus on the main point(s). Return only the summary text, no introduction or conclusion.\n\nNote: " + noteContent;
        new AiTask(false) {
            @Override
            void deliver(String result) {
                callback.onSummary(result.trim());
            }
        }.execute(prompt);
    }

    public void extractKeyPoints(String noteContent, KeyPointCallback callback) {
        String prompt = "Extract the 3-5 most important key points from this note as a JSON array. Each point should be concise. If note is short, return available important information.\n\nNote: " + noteContent;
        new AiTask(true) {
            @Override
            void deliver(String result) {
                callback.onKeyPoints(parseStringArray(result));
            }
        }.execute(prompt);
    }

    public void improveText(String noteContent, ImproveCallback callback) {
        String prompt = "Improve and proofread this note text. Fix grammar, make it more concise and clear, but keep the original meaning. Return only the improved text, no analysis or explanation.\n\nNote: " + noteContent;
        new AiTask(false) {
            @Override
            void deliver(String result) {
                callback.onImproved(result.trim());
            }
        }.execute(prompt);
    }

    public void analyzeNote(String noteContent, AnalyzeCallback callback) {
        String prompt = "Analyze this personal note and reply in Vietnamese using plain text with these short sections: "
                + "\"Tổng quan\", \"Điểm chính\", \"Việc cần làm\" (only if any), \"Gợi ý\". "
                + "Keep it concise.\n\nNote:\n" + noteContent;
        new AiTask(false) {
            @Override
            void deliver(String result) {
                callback.onResult(result.trim());
            }
        }.onError(callback::onError).execute(prompt);
    }

    public void analyzeNotes(String notesContent, AnalyzeCallback callback) {
        String prompt = "Analyze these personal notes as a whole and reply in Vietnamese using plain text with these short sections: "
                + "\"Tổng quan\", \"Điểm chính\", \"Việc cần làm\" (only if any), \"Gợi ý\". "
                + "Keep it concise.\n\nNotes:\n" + notesContent;
        new AiTask(false) {
            @Override
            void deliver(String result) {
                callback.onResult(result.trim());
            }
        }.onError(callback::onError).execute(prompt);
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

    public interface AnalyzeCallback {
        void onResult(String analysis);

        void onError(String message);
    }

    private interface AiErrorListener {
        void onError(String message);
    }
}
