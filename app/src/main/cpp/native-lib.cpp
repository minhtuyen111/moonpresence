#include <jni.h>
#include <android/log.h>
#include <ctime>
#include <memory>
#include <string>

#define DISCORDPP_IMPLEMENTATION
#include "include/discordpp.h"

#define TAG "MP"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, TAG, __VA_ARGS__)

static const char* kScheme = "discord-moonpresence";

struct Cfg {
    std::string name, details, state, btnLabel, btnUrl;
    bool timer = true;
    uint64_t start = 0;
};

static std::shared_ptr<discordpp::Client> g_client;
static uint64_t g_appId = 0;
static bool g_ready = false;
static bool g_hasCfg = false;
static Cfg g_cfg;
static std::string g_refresh;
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

    if (g_cfg.timer) {
        discordpp::ActivityTimestamps ts;
        ts.SetStart(g_cfg.start ? g_cfg.start : (uint64_t)std::time(nullptr));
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
        else g_status = "Loi presence: " + r.Error();
    });
}

static void ApplyToken(std::shared_ptr<discordpp::Client> client, const std::string& access,
                       bool connect) {
    client->UpdateToken(discordpp::AuthorizationTokenType::Bearer, access,
        [client, connect](discordpp::ClientResult r) {
            if (client != g_client) return;
            if (!r.Successful()) { g_status = "UpdateToken loi: " + r.Error(); return; }
            if (connect) { g_status = "Dang ket noi..."; client->Connect(); }
        });
}

static void RefreshAndApply(std::shared_ptr<discordpp::Client> client, bool connect) {
    if (g_refresh.empty()) { g_status = "Thieu refresh token"; return; }
    client->RefreshToken(g_appId, g_refresh,
        [client, connect](discordpp::ClientResult r, std::string access, std::string refresh,
                          discordpp::AuthorizationTokenType, int32_t, std::string) {
            if (client != g_client) return;
            if (!r.Successful()) { g_status = "Refresh token loi: " + r.Error(); return; }
            g_refresh = refresh;
            ApplyToken(client, access, connect);
        });
}

static void SetupClient(uint64_t appId) {
    if (g_client) { g_client->Disconnect(); g_client.reset(); }
    g_ready = false;
    g_appId = appId;

    g_client = std::make_shared<discordpp::Client>();
    g_client->AddLogCallback([](std::string msg, discordpp::LoggingSeverity) {
        LOGI("%s", msg.c_str());
    }, discordpp::LoggingSeverity::Warning);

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

    g_client->SetTokenExpirationCallback([]() {
        if (g_client) RefreshAndApply(g_client, false);
    });

    g_client->SetApplicationId(g_appId);
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_moonpresence_Native_nativeConnect(JNIEnv*, jobject, jlong appId) {
    SetupClient((uint64_t)appId);
    g_status = "Dang dang nhap...";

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
            [client](discordpp::ClientResult r, std::string access, std::string refresh,
                     discordpp::AuthorizationTokenType, int32_t, std::string) {
                if (client != g_client) return;
                if (!r.Successful()) { g_status = "Lay token loi: " + r.Error(); return; }
                g_refresh = refresh;
                ApplyToken(client, access, true);
            });
    });
}

// Dùng khi service được hệ thống khởi động lại: đăng nhập lại bằng refresh token đã lưu
extern "C" JNIEXPORT void JNICALL
Java_com_example_moonpresence_Native_nativeConnectWithRefresh(JNIEnv* env, jobject, jlong appId,
                                                              jbyteArray refresh) {
    SetupClient((uint64_t)appId);
    g_refresh = ToStr(env, refresh);
    g_status = "Dang ket noi lai...";
    RefreshAndApply(g_client, true);
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_example_moonpresence_Native_nativeGetRefreshToken(JNIEnv* env, jobject) {
    return env->NewStringUTF(g_refresh.c_str());
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_moonpresence_Native_nativeSetPresence(
    JNIEnv* env, jobject, jbyteArray name, jbyteArray details, jbyteArray state,
    jbyteArray btnLabel, jbyteArray btnUrl, jboolean timer, jlong startSec) {
    g_cfg.name = ToStr(env, name);
    g_cfg.details = ToStr(env, details);
    g_cfg.state = ToStr(env, state);
    g_cfg.btnLabel = ToStr(env, btnLabel);
    g_cfg.btnUrl = ToStr(env, btnUrl);
    g_cfg.timer = timer;
    g_cfg.start = startSec > 0 ? (uint64_t)startSec : 0;
    g_hasCfg = true;
    SendPresence();
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_moonpresence_Native_nativeStop(JNIEnv*, jobject) {
    if (g_client) {
        g_client->ClearRichPresence();
        g_client->Disconnect();
    }
    g_ready = false;
    g_refresh.clear();
    g_status = "Da dung";
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_moonpresence_Native_nativeTick(JNIEnv*, jobject) {
    discordpp::RunCallbacks();
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_example_moonpresence_Native_nativeStatus(JNIEnv* env, jobject) {
    return env->NewStringUTF(g_status.c_str());
}
