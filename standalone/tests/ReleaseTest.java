package com.android.launcher3.settings;

import org.json.JSONArray;
import org.json.JSONObject;

/** Host assertions. Run against compiled release classes, Kotlin stdlib and org.json. */
public final class ReleaseTest {
    private static JSONObject asset(String name) throws Exception {
        return new JSONObject().put("name", name).put("size", 16900000)
                .put("state", "uploaded").put("digest", "sha256:" + "f".repeat(64))
                .put("browser_download_url", "https://github.com/" + ReleaseStoreKt.REPO
                        + "/releases/download/v0.1.0/" + name);
    }

    public static void main(String[] args) throws Exception {
        JSONArray releases = new JSONArray();
        assert ReleaseStoreKt.latest(releases, 31) == null;
        JSONArray assets = new JSONArray()
                .put(asset("Unbound-1.1.0-2.apk"))
                .put(asset("Unbound-0.1.0-3.apk"))
                .put(asset("Unbound-0.2.0-10-min35.apk"))
                .put(asset("Unbound-0.3.0-15.apk").put("digest", ""))
                .put(asset("Unbound-0.3.0-20.apk").put("browser_download_url", "https://example.org"))
                .put(asset("Other-0.2.1-88.apk"));
        releases.put(new JSONObject().put("assets", assets).put("body", "Beta"));
        releases.put(new JSONObject().put("tag_name", "core-v0.5.0")
                .put("assets", new JSONArray()
                        .put(asset("Unbound-Core-0.5.0-99.apk"))
                        .put(asset("Unbound-0.5.0-99.apk"))));
        releases.put(new JSONObject().put("draft", true)
                .put("assets", new JSONArray().put(asset("Unbound-0.4.0-50.apk"))));
        assert ReleaseStoreKt.latest(releases, 31).getCode() == 3;
        assert ReleaseStoreKt.latest(releases, 35).getCode() == 10;
        assert ReleaseStoreKt.latest(releases, 35).getNotes().equals("Beta");
        assert ReleaseStoreKt.latest(releases, 30) == null;
        JSONArray legacy = new JSONArray().put(new JSONObject().put("assets", new JSONArray()
                .put(new JSONObject().put("name", "Unbound-0.2.0-7.apk").put("size", 16900000)
                        .put("state", "uploaded").put("digest", "sha256:" + "a".repeat(64))
                        .put("browser_download_url",
                                "https://github.com/thsnek/android_packages_apps_Trebuchet/releases/download/v0.2.0/Unbound-0.2.0-7.apk"))));
        assert ReleaseStoreKt.latest(legacy, 31).getCode() == 7;
    }
}
