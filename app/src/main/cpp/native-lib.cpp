#include <jni.h>
#include <android/log.h>
#include <ctime>
#include <memory>
#include <string>
#include <utility>

#define DISCORDPP_IMPLEMENTATION
#include "include/discordpp.h"

#define TAG "MoonPresence"

#define LOGI(...) \
    __android_log_print(ANDROID_LOG_INFO, TAG, __VA_ARGS__)

#define LOGE(...) \
    __android_log_print(ANDROID_LOG_ERROR, TAG, __VA_ARGS__)

static std::shared_ptr<discordpp::Client> g_client;

static std::string JStringToString(
        JNIEnv* env,
        jstring value) {

    if (!value) {
        return "";
    }

    const char* chars =
        env->GetStringUTFChars(
            value,
            nullptr
        );

    std::string result =
        chars ? chars : "";

    if (chars) {
        env->ReleaseStringUTFChars(
            value,
            chars
        );
    }

    return result;
}

static void StartPresence(
        uint64_t appId,
        const std::string& activityName,
        const std::string& details,
        const std::string& state,
        const std::string& imageKey) {

    try {
        if (!g_client) {
            g_client =
                std::make_shared<
                    discordpp::Client
                >();
        }

        /*
         * Đổi Application ID runtime.
         */
        g_client->SetApplicationId(appId);

        discordpp::Activity activity;

        activity.SetType(
            discordpp::ActivityTypes::Playing
        );

        activity.SetName(
            activityName
        );

        if (!details.empty()) {
            activity.SetDetails(
                details
            );
        }

        if (!state.empty()) {
            activity.SetState(
                state
            );
        }

        if (!imageKey.empty()) {
            discordpp::ActivityAssets assets;

            assets.SetLargeImage(
                imageKey
            );

            activity.SetAssets(
                assets
            );
        }

        /*
         * Timer bắt đầu tại thời điểm START.
         *
         * Không đặt end time nên timer không tự kết thúc.
         */
        discordpp::ActivityTimestamps timestamps;

        timestamps.SetStart(
            static_cast<uint64_t>(
                std::time(nullptr)
            )
        );

        activity.SetTimestamps(
            timestamps
        );

        g_client->UpdateRichPresence(
            std::move(activity),
            [](const discordpp::ClientResult& result) {

                if (result.Successful()) {
                    LOGI(
                        "Discord Rich Presence OK"
                    );
                } else {
                    LOGE(
                        "Discord Rich Presence ERROR: %s",
                        result.Error().c_str()
                    );
                }
            }
        );

    } catch (...) {
        LOGE(
            "Exception while starting presence"
        );
    }
}

extern "C"
JNIEXPORT void JNICALL
Java_com_example_moonpresence_PresenceService_nativeStart(
        JNIEnv* env,
        jobject,
        jlong appId,
        jstring activityName,
        jstring details,
        jstring state,
        jstring imageKey) {

    const std::string name =
        JStringToString(
            env,
            activityName
        );

    const std::string detailText =
        JStringToString(
            env,
            details
        );

    const std::string stateText =
        JStringToString(
            env,
            state
        );

    const std::string image =
        JStringToString(
            env,
            imageKey
        );

    StartPresence(
        static_cast<uint64_t>(appId),
        name,
        detailText,
        stateText,
        image
    );
}

extern "C"
JNIEXPORT void JNICALL
Java_com_example_moonpresence_PresenceService_nativeTick(
        JNIEnv*,
        jobject) {

    try {
        discordpp::RunCallbacks();
    } catch (...) {
        LOGE(
            "Exception while running Discord callbacks"
        );
    }
}

extern "C"
JNIEXPORT void JNICALL
Java_com_example_moonpresence_PresenceService_nativeStop(
        JNIEnv*,
        jobject) {

    try {
        if (g_client) {
            g_client->ClearRichPresence();

            LOGI(
                "Discord Rich Presence cleared"
            );
        }
    } catch (...) {
        LOGE(
            "Exception while clearing presence"
        );
    }
}