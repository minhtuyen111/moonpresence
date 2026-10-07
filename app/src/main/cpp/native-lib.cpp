#include <jni.h>
#include <android/log.h>
#include <ctime>
#include <cstdint>
#include <memory>
#include <string>
#include <utility>
#include <exception>

#define DISCORDPP_IMPLEMENTATION
#include "include/discordpp.h"

#define TAG "MoonPresence"

#define LOGI(...) \
    __android_log_print(ANDROID_LOG_INFO, TAG, __VA_ARGS__)

#define LOGE(...) \
    __android_log_print(ANDROID_LOG_ERROR, TAG, __VA_ARGS__)

static std::shared_ptr<discordpp::Client> g_client;
static bool g_presenceStarted = false;

static std::string JStringToString(
        JNIEnv* env,
        jstring value) {

    if (!value) {
        return "";
    }

    const char* chars =
        env->GetStringUTFChars(value, nullptr);

    std::string result =
        chars ? chars : "";

    if (chars) {
        env->ReleaseStringUTFChars(value, chars);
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
        LOGI("StartPresence begin");

        if (!g_client) {
            LOGI("Creating Discord client");

            g_client =
                std::make_shared<discordpp::Client>();

            LOGI("Discord client created");
        }

        LOGI(
            "Setting Application ID: %llu",
            static_cast<unsigned long long>(appId)
        );

        g_client->SetApplicationId(appId);

        LOGI("Application ID set");

        discordpp::Activity activity;

        activity.SetType(
            discordpp::ActivityTypes::Playing
        );

        activity.SetName(
            activityName
        );

        if (!details.empty()) {
            activity.SetDetails(details);
        }

        if (!state.empty()) {
            activity.SetState(state);
        }

        if (!imageKey.empty()) {
            discordpp::ActivityAssets assets;

            assets.SetLargeImage(imageKey);

            activity.SetAssets(assets);
        }

        discordpp::ActivityTimestamps timestamps;

        timestamps.SetStart(
            static_cast<uint64_t>(
                std::time(nullptr)
            )
        );

        activity.SetTimestamps(timestamps);

        LOGI("Activity built");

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

        g_presenceStarted = true;

        LOGI("UpdateRichPresence submitted");

    } catch (const std::exception& e) {

        LOGE(
            "C++ exception in StartPresence: %s",
            e.what()
        );

    } catch (...) {

        LOGE(
            "Unknown C++ exception in StartPresence"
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

    try {
        LOGI("nativeStart called");

        if (appId <= 0) {
            LOGE("Invalid Application ID");
            return;
        }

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

        if (name.empty()) {
            LOGE("Activity name is empty");
            return;
        }

        LOGI(
            "Starting presence: %s",
            name.c_str()
        );

        StartPresence(
            static_cast<uint64_t>(appId),
            name,
            detailText,
            stateText,
            image
        );

        LOGI("nativeStart finished");

    } catch (const std::exception& e) {

        LOGE(
            "C++ exception in nativeStart: %s",
            e.what()
        );

    } catch (...) {

        LOGE(
            "Unknown C++ exception in nativeStart"
        );
    }
}

extern "C"
JNIEXPORT void JNICALL
Java_com_example_moonpresence_PresenceService_nativeTick(
        JNIEnv*,
        jobject) {

    try {

        discordpp::RunCallbacks();

    } catch (const std::exception& e) {

        LOGE(
            "C++ exception in RunCallbacks: %s",
            e.what()
        );

    } catch (...) {

        LOGE(
            "Unknown C++ exception in RunCallbacks"
        );
    }
}

extern "C"
JNIEXPORT void JNICALL
Java_com_example_moonpresence_PresenceService_nativeStop(
        JNIEnv*,
        jobject) {

    try {

        LOGI("nativeStop called");

        if (!g_client) {
            LOGI("No Discord client to stop");
            return;
        }

        if (g_presenceStarted) {

            g_client->ClearRichPresence();

            LOGI(
                "Discord Rich Presence cleared"
            );

            g_presenceStarted = false;
        }

    } catch (const std::exception& e) {

        LOGE(
            "C++ exception in nativeStop: %s",
            e.what()
        );

    } catch (...) {

        LOGE(
            "Unknown C++ exception in nativeStop"
        );
    }
}