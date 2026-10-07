#include <jni.h>
#include <android/log.h>
#include <ctime>
#include <memory>
#include <string>
#include <utility>

#define DISCORDPP_IMPLEMENTATION
#include "include/discordpp.h"

#define TAG "MoonPresence"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, TAG, __VA_ARGS__)

static std::shared_ptr<discordpp::Client> g_client;
static uint64_t g_appId = 0;
static std::string g_gameName;
static bool g_running = false;

static std::string JStringToString(JNIEnv* env, jstring value) {
    if (!value) return "";

    const char* chars = env->GetStringUTFChars(value, nullptr);
    if (!chars) return "";

    std::string result(chars);
    env->ReleaseStringUTFChars(value, chars);
    return result;
}

static void SendPresence() {
    if (!g_client || !g_running) return;

    discordpp::Activity activity;

    activity.SetType(discordpp::ActivityTypes::Playing);
    activity.SetName(g_gameName);

    activity.SetDetails("DÒNG 2");
    activity.SetState("DÒNG 3");

    discordpp::ActivityAssets assets;
    assets.SetLargeImage("moon");
    activity.SetAssets(assets);

    discordpp::ActivityTimestamps ts;
    ts.SetStart((uint64_t)std::time(nullptr));
    activity.SetTimestamps(ts);

    discordpp::ActivityButton button;
    button.SetLabel("NHÃN NÚT");
    button.SetUrl("https://example.com");
    activity.AddButton(button);

    g_client->UpdateRichPresence(
        std::move(activity),
        [](discordpp::ClientResult r) {
            if (r.Successful())
                LOGI("Rich Presence da cap nhat");
            else
                LOGE("UpdateRichPresence loi: %s", r.Error().c_str());
        }
    );
}

extern "C"
JNIEXPORT void JNICALL
Java_com_example_moonpresence_MainActivity_nativeStart(
    JNIEnv* env,
    jobject,
    jlong appId,
    jstring gameName
) {
    g_appId = (uint64_t)appId;
    g_gameName = JStringToString(env, gameName);

    if (g_appId == 0 || g_gameName.empty()) {
        LOGE("App ID hoac ten game khong hop le");
        return;
    }

    g_running = true;

    g_client = std::make_shared<discordpp::Client>();

    g_client->AddLogCallback(
        [](std::string msg, discordpp::LoggingSeverity sev) {
            LOGI("[SDK %d] %s", (int)sev, msg.c_str());
        },
        discordpp::LoggingSeverity::Info
    );

    g_client->SetStatusChangedCallback(
        [](discordpp::Client::Status status,
           discordpp::Client::Error err,
           int32_t detail) {

            LOGI(
                "Status: %s",
                discordpp::Client::StatusToString(status).c_str()
            );

            if (status == discordpp::Client::Status::Ready) {
                SendPresence();
            } else if (err != discordpp::Client::Error::None) {
                LOGE(
                    "Loi: %s (%d)",
                    discordpp::Client::ErrorToString(err).c_str(),
                    detail
                );
            }
        }
    );

    g_client->SetApplicationId(g_appId);

    auto verifier =
        g_client->CreateAuthorizationCodeVerifier();

    discordpp::AuthorizationArgs args;

    args.SetClientId(g_appId);
    args.SetScopes(
        discordpp::Client::GetDefaultPresenceScopes()
    );
    args.SetCodeChallenge(verifier.Challenge());

    g_client->Authorize(
        args,
        [verifier](
            discordpp::ClientResult result,
            std::string code,
            std::string redirectUri
        ) {
            if (!result.Successful()) {
                LOGE(
                    "Authorize loi: %s",
                    result.Error().c_str()
                );
                return;
            }

            g_client->GetToken(
                g_appId,
                code,
                verifier.Verifier(),
                redirectUri,
                [](
                    discordpp::ClientResult r,
                    std::string accessToken,
                    std::string,
                    discordpp::AuthorizationTokenType,
                    int32_t,
                    std::string
                ) {
                    if (!r.Successful()) {
                        LOGE(
                            "GetToken loi: %s",
                            r.Error().c_str()
                        );
                        return;
                    }

                    g_client->UpdateToken(
                        discordpp::AuthorizationTokenType::Bearer,
                        accessToken,
                        [](discordpp::ClientResult r2) {
                            if (r2.Successful()) {
                                g_client->Connect();
                            } else {
                                LOGE(
                                    "UpdateToken loi: %s",
                                    r2.Error().c_str()
                                );
                            }
                        }
                    );
                }
            );
        }
    );
}

extern "C"
JNIEXPORT void JNICALL
Java_com_example_moonpresence_MainActivity_nativeTick(
    JNIEnv*,
    jobject
) {
    discordpp::RunCallbacks();
}

extern "C"
JNIEXPORT void JNICALL
Java_com_example_moonpresence_MainActivity_nativeStop(
    JNIEnv*,
    jobject
) {
    LOGI("nativeStop called");

    g_running = false;

    if (g_client) {
        g_client->ClearRichPresence();
        g_client.reset();
    }

    g_gameName.clear();
    g_appId = 0;

    LOGI("nativeStop finished");
}
