#include <jni.h>
#include <android/log.h>
#include <ctime>
#include <memory>
#include <string>
#include <utility>

#define DISCORDPP_IMPLEMENTATION
#include "include/discordpp.h"

#define TAG "LeMinhTuyen"

#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, TAG, __VA_ARGS__)

static std::shared_ptr<discordpp::Client> g_client;
static uint64_t g_appId = 0;

static std::string g_gameName;
static std::string g_details;
static std::string g_state;
static bool g_showTime = true;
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

    if (!g_details.empty())
        activity.SetDetails(g_details);

    if (!g_state.empty())
        activity.SetState(g_state);

    if (g_showTime) {
        discordpp::ActivityTimestamps ts;
        ts.SetStart((uint64_t)std::time(nullptr));
        activity.SetTimestamps(ts);
    }

    g_client->UpdateRichPresence(
        std::move(activity),
        [](discordpp::ClientResult result) {
            if (result.Successful()) {
                LOGI("Rich Presence da cap nhat");
            } else {
                LOGE(
                    "UpdateRichPresence loi: %s",
                    result.Error().c_str()
                );
            }
        }
    );
}

extern "C"
JNIEXPORT void JNICALL
Java_com_example_moonpresence_MainActivity_nativeStart(
    JNIEnv* env,
    jobject,
    jlong appId,
    jstring gameName,
    jstring details,
    jstring state,
    jboolean showTime
) {
    g_appId = (uint64_t)appId;
    g_gameName = JStringToString(env, gameName);
    g_details = JStringToString(env, details);
    g_state = JStringToString(env, state);
    g_showTime = showTime;

    if (g_appId == 0 || g_gameName.empty()) {
        LOGE("App ID hoac ten game khong hop le");
        return;
    }

    g_running = true;

    if (g_client) {
        g_client->ClearRichPresence();
        g_client->Disconnect();
        g_client.reset();
    }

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
                return;
            }

            if (err != discordpp::Client::Error::None) {
                LOGE(
                    "Discord loi: %s (%d)",
                    discordpp::Client::ErrorToString(err).c_str(),
                    detail
                );
            }
        }
    );

    g_client->SetApplicationId(g_appId);

    discordpp::DeviceAuthorizationArgs args;

    args.SetClientId(g_appId);
    args.SetScopes(
        discordpp::Client::GetDefaultPresenceScopes()
    );

    g_client->GetTokenFromDevice(
        args,
        [](discordpp::ClientResult result,
           std::string accessToken,
           std::string,
           discordpp::AuthorizationTokenType,
           int32_t,
           std::string) {

            if (!result.Successful()) {
                LOGE(
                    "Device auth loi: %s",
                    result.Error().c_str()
                );
                return;
            }

            LOGI("Nhan access token");

            if (!g_client || !g_running)
                return;

            g_client->UpdateToken(
                discordpp::AuthorizationTokenType::Bearer,
                accessToken,
                [](discordpp::ClientResult tokenResult) {

                    if (!tokenResult.Successful()) {
                        LOGE(
                            "UpdateToken loi: %s",
                            tokenResult.Error().c_str()
                        );
                        return;
                    }

                    if (!g_client || !g_running)
                        return;

                    LOGI("Dang Connect Discord");
                    g_client->Connect();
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
    LOGI("STOP");

    g_running = false;

    if (g_client) {
        g_client->ClearRichPresence();
        g_client->Disconnect();
    }
}
