
#define DISCORDPP_IMPLEMENTATION
#include <discord_partner_sdk/discordpp.h>

#include <jni.h>
#include <android/log.h>

#include <memory>
#include <thread>
#include <atomic>
#include <chrono>
#include <string>
#include <cstdlib>

#define LOG_TAG "HalkaBoroloxRPC"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

static std::shared_ptr<discordpp::Client> discordClient;
static std::atomic<bool> callbackRunning(false);
static std::thread callbackThread;

extern "C"
JNIEXPORT jboolean JNICALL
Java_com_hridoyksa_halkaboroloxrpc_MainActivity_nativeStart(
        JNIEnv* env,
        jobject,
        jstring applicationId) {

    if (discordClient != nullptr) {
        return JNI_TRUE;
    }

    const char* appIdChars = env->GetStringUTFChars(applicationId, nullptr);
    if (appIdChars == nullptr) {
        return JNI_FALSE;
    }

    uint64_t appId = 0;

    try {
        appId = std::stoull(appIdChars);
    } catch (...) {
        env->ReleaseStringUTFChars(applicationId, appIdChars);
        LOGE("Invalid Discord Application ID");
        return JNI_FALSE;
    }

    env->ReleaseStringUTFChars(applicationId, appIdChars);

    discordClient = std::make_shared<discordpp::Client>();
    discordClient->SetApplicationId(appId);

    callbackRunning = true;

    callbackThread = std::thread([]() {
        while (callbackRunning.load()) {
            discordpp::RunCallbacks();
            std::this_thread::sleep_for(
                std::chrono::milliseconds(10)
            );
        }
    });

    LOGI("Discord RPC initialized");
    return JNI_TRUE;
}

extern "C"
JNIEXPORT jboolean JNICALL
Java_com_hridoyksa_halkaboroloxrpc_MainActivity_nativeUpdatePresence(
        JNIEnv* env,
        jobject,
        jstring gameName,
        jstring details,
        jstring state) {

    if (discordClient == nullptr) {
        return JNI_FALSE;
    }

    const char* game = env->GetStringUTFChars(gameName, nullptr);
    const char* detail = env->GetStringUTFChars(details, nullptr);
    const char* currentState = env->GetStringUTFChars(state, nullptr);

    if (!game || !detail || !currentState) {
        if (game) env->ReleaseStringUTFChars(gameName, game);
        if (detail) env->ReleaseStringUTFChars(details, detail);
        if (currentState) env->ReleaseStringUTFChars(state, currentState);
        return JNI_FALSE;
    }

    discordpp::Activity activity;
    activity.SetType(discordpp::ActivityTypes::Playing);
    activity.SetName(game);
    activity.SetDetails(detail);
    activity.SetState(currentState);

    discordClient->UpdateRichPresence(
        activity,
        [](discordpp::ClientResult result) {
            if (result.Successful()) {
                LOGI("Rich Presence updated");
            } else {
                LOGE("Rich Presence update failed");
            }
        }
    );

    env->ReleaseStringUTFChars(gameName, game);
    env->ReleaseStringUTFChars(details, detail);
    env->ReleaseStringUTFChars(state, currentState);

    return JNI_TRUE;
}
