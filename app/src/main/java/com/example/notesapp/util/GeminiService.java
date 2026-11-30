package com.example.notesapp.util;

import android.content.Context;
import android.os.AsyncTask;
import android.widget.Toast;

import com.google.ai.generativelanguage.GenerativeModel;
import com.google.ai.generativelanguage.GenerationConfig;
import com.google.ai.generativelanguage.Type;
import com.google.gson.Gson;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class GeminiService {

    private static final String MODEL_NAME = "gemini-1.5-flash";
    private GenerativeModel model;
    private Context context;

    public GeminiService(Context context) {
        this.context = context;
        String apiKey = "YOUR_GEMINI_API_KEY_HERE";
        model = new GenerativeModel(apiKey, MODEL_NAME);
    }

    public void extractActionItems(String noteContent, ActionItemCallback callback) {
        new AsyncTask<String, Void, String>() {
            @Override
            protected String doInBackground(String... params) {
                String content = params[0];
                try {
                    String prompt = "Extract all action items, tasks, or things to do from this note. Return as a JSON array of strings. If none found, return empty array [].\n\nNote: " + content;
                    String response = model.generateContent(prompt);
                    return response;
                } catch (Exception e) {
                    e.printStackTrace();
                    return "[]";
                }
            }
            @Override
            protected void onPostExecute(String result) {
                try {
                    Gson gson = new Gson();
                    Type listType = com.google.gson.reflect.TypeToken<List<String>>.getType();
                    List<String> items = gson.fromJson(result, listType);
                    if (items == null) items = new ArrayList<>();
                    callback.onResult(items);
                } catch (Exception e) {
                    callback.onResult(new ArrayList<>());
                }
            }
        }.execute(noteContent);
    }

    public void summarizeNote(String noteContent, SummarizeCallback callback) {
        new AsyncTask<String, Void, String>() {
            @Override
            protected String doInBackground(String... params) {
                String content = params[0];
                try {
                    String prompt = "Summarize this note in 2-3 concise sentences. Focus on the main point(s). Return only the summary text, no introduction or conclusion.\n\nNote: " + content;
                    String response = model.generateContent(prompt);
                    return response;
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
                String content = params[0];
                try {
                    String prompt = "Extract the 3-5 most important key points from this note as a JSON array. Each point should be concise. If note is short, return available important information.\n\nNote: " + content;
                    String response = model.generateContent(prompt);
                    return response;
                } catch (Exception e) {
                    e.printStackTrace();
                    return "[]";
                }
            }
            @Override
            protected void onPostExecute(String result) {
                try {
                    Gson gson = new Gson();
                    Type listType = com.google.gson.reflect.TypeToken<List<String>>.getType();
                    List<String> points = gson.fromJson(result, listType);
                    if (points == null) points = new ArrayList<>();
                    callback.onKeyPoints(points);
                } catch (Exception e) {
                    callback.onKeyPoints(new ArrayList<>());
                }
            }
        }.execute(noteContent);
    }

    public void improveText(String noteContent, ImproveCallback callback) {
        new AsyncTask<String, Void, String>() {
            @Override
            protected String doInBackground(String... params) {
                String content = params[0];
                try {
                    String prompt = "Improve and proofread this note text. Fix grammar, make it more concise and clear, but keep the original meaning. Return only the improved text, no analysis or explanation.\n\nNote: " + content;
                    String response = model.generateContent(prompt);
                    return response;
                } catch (Exception e) {
                    e.printStackTrace();
                    return content;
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