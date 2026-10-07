#include <jni.h>
#include <android/log.h>
#include <ctime>
#include <memory>

#define DISCORDPP_IMPLEMENTATION
#include "include/discordpp.h"

#define TAG "MoonPresence"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, TAG, __VA_ARGS__)

static std::shared_ptr<discordpp::Client> g_client;

static void StartPresence() {
    if (!g_client) {
        g_client = std::make_shared<discordpp::Client>();
    }

    // Android Rich Presence không cần OAuth/Connect.
    g_client->SetApplicationId(1557368820430274604ULL);

    discordpp::Activity activity;
    activity.SetType(discordpp::ActivityTypes::Playing);

    // Tên hiển thị chính
    activity.SetName("ARK: Survival Evolved");

    // Có thể đổi 2 dòng này tùy fen muốn hiện gì
    activity.SetDetails("Survival Evolved");
    activity.SetState("Playing");

    // Asset đã upload trong Developer Portal
    discordpp::ActivityAssets assets;
    assets.SetLargeImage("79714");
    activity.SetAssets(assets);

    // Timer bắt đầu ngay lúc START
    discordpp::ActivityTimestamps timestamps;
    timestamps.SetStart((uint64_t)std::time(nullptr));
    activity.SetTimestamps(timestamps);

    g_client->UpdateRichPresence(
        activity,
        [](const discordpp::ClientResult& result) {
            if (result.Successful()) {
                LOGI("Rich Presence OK");
            } else {
                LOGE("Rich Presence ERROR: %s", result.Error().c_str());
            }
        }
    );
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_moonpresence_MainActivity_nativeStart(
        JNIEnv*, jobject, jlong) {
    StartPresence();
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_moonpresence_MainActivity_nativeTick(
        JNIEnv*, jobject) {
    discordpp::RunCallbacks();
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_moonpresence_MainActivity_nativeStop(
        JNIEnv*, jobject) {

    if (g_client) {
        g_client->ClearRichPresence();
        LOGI("Rich Presence cleared");
    }
}