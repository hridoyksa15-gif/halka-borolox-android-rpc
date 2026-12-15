#define DISCORDPP_IMPLEMENTATION

#include <discord_partner_sdk/discordpp.h>

#include <jni.h>
#include <android/log.h>

#include <memory>
#include <thread>
#include <atomic>
#include <chrono>
#include <string>
#include <cstdint>
#include <mutex>

#define LOG_TAG "HalkaBoroloxRPC"

#define LOGI(...) \
    __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)

#define LOGE(...) \
    __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

static std::shared_ptr<discordpp::Client> discordClient;

static std::atomic<bool> callbackRunning(false);

static std::thread callbackThread;

static std::mutex clientMutex;

extern "C"
JNIEXPORT jboolean JNICALL
Java_com_hridoyksa_halkaboroloxrpc_MainActivity_nativeStart(
        JNIEnv* env,
        jobject,
        jstring applicationId) {

    std::lock_guard<std::mutex> lock(clientMutex);

    if (discordClient != nullptr) {
        return JNI_TRUE;
    }

    const char* chars =
        env->GetStringUTFChars(applicationId, nullptr);

    if (chars == nullptr) {
        return JNI_FALSE;
    }

    uint64_t appId = 0;

    try {
        appId = std::stoull(chars);
    } catch (...) {
        env->ReleaseStringUTFChars(applicationId, chars);
        LOGE("Invalid Application ID");
        return JNI_FALSE;
    }

    env->ReleaseStringUTFChars(applicationId, chars);

    if (appId == 0) {
        return JNI_FALSE;
    }

    discordClient =
        std::make_shared<discordpp::Client>();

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

    std::lock_guard<std::mutex> lock(clientMutex);

    if (discordClient == nullptr) {
        return JNI_FALSE;
    }

    const char* gameChars =
        env->GetStringUTFChars(gameName, nullptr);

    const char* detailChars =
        env->GetStringUTFChars(details, nullptr);

    const char* stateChars =
        env->GetStringUTFChars(state, nullptr);

    if (!gameChars || !detailChars || !stateChars) {
        if (gameChars) {
            env->ReleaseStringUTFChars(gameName, gameChars);
        }

        if (detailChars) {
            env->ReleaseStringUTFChars(details, detailChars);
        }

        if (stateChars) {
            env->ReleaseStringUTFChars(state, stateChars);
        }

        return JNI_FALSE;
    }

    std::string game(gameChars);
    std::string detail(detailChars);
    std::string currentState(stateChars);

    env->ReleaseStringUTFChars(gameName, gameChars);
    env->ReleaseStringUTFChars(details, detailChars);
    env->ReleaseStringUTFChars(state, stateChars);

    discordpp::Activity activity;

    activity.SetType(
        discordpp::ActivityTypes::Playing
    );

    activity.SetName(game);
    activity.SetDetails(detail);
    activity.SetState(currentState);

    discordClient->UpdateRichPresence(
        activity,
        [](discordpp::ClientResult result) {
            if (result.Successful()) {
                LOGI("Rich Presence updated.");
            } else {
                LOGE("Rich Presence update failed.");
            }
        }
    );

    return JNI_TRUE;
}

extern "C"
JNIEXPORT jboolean JNICALL
Java_com_hridoyksa_halkaboroloxrpc_MainActivity_nativeClearPresence(
        JNIEnv*,
        jobject) {

    std::lock_guard<std::mutex> lock(clientMutex);

    if (discordClient == nullptr) {
        return JNI_FALSE;
    }

    discordClient->ClearRichPresence();

    return JNI_TRUE;
}

extern "C"
JNIEXPORT jboolean JNICALL
Java_com_hridoyksa_halkaboroloxrpc_MainActivity_nativeStop(
        JNIEnv*,
        jobject) {

    {
        std::lock_guard<std::mutex> lock(clientMutex);

        if (discordClient != nullptr) {
            discordClient->ClearRichPresence();
        }
    }

    std::this_thread::sleep_for(
        std::chrono::milliseconds(100)
    );

    callbackRunning = false;

    if (callbackThread.joinable()) {
        callbackThread.join();
    }

    {
        std::lock_guard<std::mutex> lock(clientMutex);
        discordClient.reset();
    }

    LOGI("Discord RPC stopped.");

    return JNI_TRUE;
}
