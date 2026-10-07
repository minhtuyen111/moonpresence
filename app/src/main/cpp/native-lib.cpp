// app/src/main/cpp/native-lib.cpp
#include <jni.h>
#include <android/log.h>
#include <ctime>
#include <memory>
#include <string>

#define DISCORDPP_IMPLEMENTATION
#include "include/discordpp.h"

#define TAG "MoonPresence"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, TAG, __VA_ARGS__)

static std::shared_ptr<discordpp::Client> g_client;
static uint64_t g_appId = 0;

// ====== SỬA NỘI DUNG Ở ĐÂY ======
static void SendPresence() {
    discordpp::Activity activity;
    activity.SetType(discordpp::ActivityTypes::Playing);
    activity.SetName("TÊN HOẠT ĐỘNG");   // dòng đậm trên cùng
    activity.SetDetails("DÒNG 2");       // dòng nhỏ
    activity.SetState("DÒNG 3");         // dòng thứ ba

    discordpp::ActivityAssets assets;
    assets.SetLargeImage("moon");        // key ảnh trong Developer Portal
    activity.SetAssets(assets);

    discordpp::ActivityTimestamps ts;
    ts.SetStart((uint64_t)std::time(nullptr));  // đếm từ lúc bật; xóa 3 dòng này nếu không muốn giờ
    activity.SetTimestamps(ts);

    discordpp::ActivityButton button;
    button.SetLabel("NHÃN NÚT");
    button.SetUrl("https://example.com");
    activity.AddButton(button);

    g_client->UpdateRichPresence(std::move(activity), [](discordpp::ClientResult r) {
        if (r.Successful()) LOGI("Rich Presence da cap nhat");
        else LOGE("UpdateRichPresence loi: %s", r.Error().c_str());
    });
}
// =================================

extern "C" JNIEXPORT void JNICALL
Java_com_example_moonpresence_MainActivity_nativeStart(JNIEnv*, jobject, jlong appId) {
    g_appId = (uint64_t)appId;
    g_client = std::make_shared<discordpp::Client>();

    g_client->AddLogCallback([](std::string msg, discordpp::LoggingSeverity sev) {
        LOGI("[SDK %d] %s", (int)sev, msg.c_str());
    }, discordpp::LoggingSeverity::Info);

    g_client->SetStatusChangedCallback(
        [](discordpp::Client::Status status, discordpp::Client::Error err, int32_t detail) {
            LOGI("Status: %s", discordpp::Client::StatusToString(status).c_str());
            if (status == discordpp::Client::Status::Ready) {
                SendPresence();
            } else if (err != discordpp::Client::Error::None) {
                LOGE("Loi: %s (%d)", discordpp::Client::ErrorToString(err).c_str(), detail);
            }
        });

    g_client->SetApplicationId(g_appId);

    auto verifier = g_client->CreateAuthorizationCodeVerifier();
    discordpp::AuthorizationArgs args;
    args.SetClientId(g_appId);
    args.SetScopes(discordpp::Client::GetDefaultPresenceScopes());
    args.SetCodeChallenge(verifier.Challenge());

    g_client->Authorize(args, [verifier](discordpp::ClientResult result, std::string code,
                                         std::string redirectUri) {
        if (!result.Successful()) {
            LOGE("Authorize loi: %s", result.Error().c_str());
            return;
        }
        g_client->GetToken(g_appId, code, verifier.Verifier(), redirectUri,
            [](discordpp::ClientResult r, std::string accessToken, std::string,
               discordpp::AuthorizationTokenType, int32_t, std::string) {
                if (!r.Successful()) {
                    LOGE("GetToken loi: %s", r.Error().c_str());
                    return;
                }
                g_client->UpdateToken(discordpp::AuthorizationTokenType::Bearer, accessToken,
                    [](discordpp::ClientResult r2) {
                        if (r2.Successful()) g_client->Connect();
                        else LOGE("UpdateToken loi: %s", r2.Error().c_str());
                    });
            });
    });
}

// Gọi liên tục (~60 lần/giây) từ Kotlin để SDK xử lý callback
extern "C" JNIEXPORT void JNICALL
Java_com_example_moonpresence_MainActivity_nativeTick(JNIEnv*, jobject) {
    discordpp::RunCallbacks();
}
