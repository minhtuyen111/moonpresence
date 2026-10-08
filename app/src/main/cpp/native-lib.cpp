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

// Scheme redirect cố định cho MỌI người dùng. Mỗi người thêm redirect
// "discord-moonpresence:/authorize/callback" trong Developer Portal của app họ.
static const char* kScheme = "discord-moonpresence";

struct Cfg {
    std::string name, details, state, image, btnLabel, btnUrl;
    bool timer = true;
};

static std::shared_ptr<discordpp::Client> g_client;
static uint64_t g_appId = 0;
static bool g_ready = false;
static bool g_hasCfg = false;
static uint64_t g_start = 0;
static Cfg g_cfg;
static std::string g_status = "Chua ket noi";

static std::string ToStr(JNIEnv* env, jbyteArray arr) {
    jsize n = env->GetArrayLength(arr);
    std::string s((size_t)n, '\0');
    if (n > 0) env->GetByteArrayRegion(arr, 0, n, reinterpret_cast<jbyte*>(&s[0]));
    return s;
}

static void SendPresence() {
    if (!g_client || !g_ready || !g_hasCfg) return;

    discordpp::Activity a;
    a.SetType(discordpp::ActivityTypes::Playing);
    if (!g_cfg.name.empty())    a.SetName(g_cfg.name);
    if (!g_cfg.details.empty()) a.SetDetails(g_cfg.details);
    if (!g_cfg.state.empty())   a.SetState(g_cfg.state);

    if (!g_cfg.image.empty()) {
        discordpp::ActivityAssets assets;
        assets.SetLargeImage(g_cfg.image);   // key asset hoặc URL ảnh
        a.SetAssets(assets);
    }
    if (g_cfg.timer) {
        if (g_start == 0) g_start = (uint64_t)std::time(nullptr);
        discordpp::ActivityTimestamps ts;
        ts.SetStart(g_start);
        a.SetTimestamps(ts);
    }
    if (!g_cfg.btnLabel.empty() && !g_cfg.btnUrl.empty()) {
        discordpp::ActivityButton b;
        b.SetLabel(g_cfg.btnLabel);
        b.SetUrl(g_cfg.btnUrl);
        a.AddButton(b);
    }

    g_client->UpdateRichPresence(std::move(a), [](discordpp::ClientResult r) {
        if (r.Successful()) g_status = "Dang hien presence";
        else { g_status = "Loi presence: " + r.Error(); LOGE("%s", g_status.c_str()); }
    });
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_moonpresence_MainActivity_nativeConnect(JNIEnv*, jobject, jlong appId) {
    if (g_client) { g_client->Disconnect(); g_client.reset(); }
    g_ready = false;
    g_start = 0;
    g_appId = (uint64_t)appId;
    g_status = "Dang dang nhap...";

    g_client = std::make_shared<discordpp::Client>();
    g_client->AddLogCallback([](std::string msg, discordpp::LoggingSeverity sev) {
        LOGI("[SDK %d] %s", (int)sev, msg.c_str());
    }, discordpp::LoggingSeverity::Info);

    g_client->SetStatusChangedCallback(
        [](discordpp::Client::Status st, discordpp::Client::Error err, int32_t detail) {
            g_status = "Trang thai: " + discordpp::Client::StatusToString(st);
            if (st == discordpp::Client::Status::Ready) {
                g_ready = true;
                SendPresence();
            } else {
                g_ready = false;
                if (err != discordpp::Client::Error::None)
                    g_status += " | " + discordpp::Client::ErrorToString(err) + " (" +
                                std::to_string(detail) + ")";
            }
        });

    g_client->SetApplicationId(g_appId);

    auto verifier = g_client->CreateAuthorizationCodeVerifier();
    discordpp::AuthorizationArgs args;
    args.SetClientId(g_appId);
    args.SetScopes(discordpp::Client::GetDefaultPresenceScopes());
    args.SetCodeChallenge(verifier.Challenge());
    args.SetCustomSchemeParam(std::string(kScheme));

    auto client = g_client;
    client->Authorize(args, [client, verifier](discordpp::ClientResult res, std::string code,
                                               std::string redirectUri) {
        if (client != g_client) return;
        if (!res.Successful()) { g_status = "Dang nhap loi: " + res.Error(); return; }
        g_status = "Dang lay token...";
        client->GetToken(g_appId, code, verifier.Verifier(), redirectUri,
            [client](discordpp::ClientResult r, std::string accessToken, std::string,
                     discordpp::AuthorizationTokenType, int32_t, std::string) {
                if (client != g_client) return;
                if (!r.Successful()) { g_status = "Lay token loi: " + r.Error(); return; }
                client->UpdateToken(discordpp::AuthorizationTokenType::Bearer, accessToken,
                    [client](discordpp::ClientResult r2) {
                        if (client != g_client) return;
                        if (r2.Successful()) { g_status = "Dang ket noi..."; client->Connect(); }
                        else g_status = "UpdateToken loi: " + r2.Error();
                    });
            });
    });
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_moonpresence_MainActivity_nativeSetPresence(
    JNIEnv* env, jobject, jbyteArray name, jbyteArray details, jbyteArray state,
    jbyteArray image, jbyteArray btnLabel, jbyteArray btnUrl, jboolean timer) {
    g_cfg.name = ToStr(env, name);
    g_cfg.details = ToStr(env, details);
    g_cfg.state = ToStr(env, state);
    g_cfg.image = ToStr(env, image);
    g_cfg.btnLabel = ToStr(env, btnLabel);
    g_cfg.btnUrl = ToStr(env, btnUrl);
    g_cfg.timer = timer;
    g_hasCfg = true;
    SendPresence();
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_moonpresence_MainActivity_nativeStop(JNIEnv*, jobject) {
    if (g_client) {
        g_client->ClearRichPresence();
        g_client->Disconnect();
    }
    g_ready = false;
    g_status = "Da dung";
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_moonpresence_MainActivity_nativeTick(JNIEnv*, jobject) {
    discordpp::RunCallbacks();
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_example_moonpresence_MainActivity_nativeStatus(JNIEnv* env, jobject) {
    return env->NewStringUTF(g_status.c_str());
}
