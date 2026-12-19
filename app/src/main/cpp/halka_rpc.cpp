#define DISCORDPP_IMPLEMENTATION

#include "discordpp.h"

#include <jni.h>
#include <android/log.h>

#include <memory>
#include <string>
#include <atomic>
#include <cstdint>
#include <exception>
#include <limits>
#include <mutex>
#include <optional>
#include <sstream>
#include <utility>
#include <vector>
#include <chrono>

#define LOG_TAG "HalkaBoroloxRPC"

#define LOGI(...) \
    __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)

#define LOGE(...) \
    __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

#define LOGW(...) \
    __android_log_print(ANDROID_LOG_WARN, LOG_TAG, __VA_ARGS__)

static constexpr char kExpectedRedirectUri[] =
    "discord-1582520786910974155:/authorize/callback";

static std::shared_ptr<discordpp::Client> discordClient;
static std::atomic<bool> firstCallbackPumpTick(true);

static std::mutex clientMutex;
static std::mutex activityMutex;
static JavaVM* javaVm = nullptr;
static jobject activityReference = nullptr;
static std::atomic<bool> authorizationInProgress(false);

class JniEnvironment {
public:
    JniEnvironment() {
        if (javaVm == nullptr) {
            return;
        }

        const jint result = javaVm->GetEnv(
            reinterpret_cast<void**>(&env_),
            JNI_VERSION_1_6
        );

        if (result == JNI_EDETACHED) {
            if (javaVm->AttachCurrentThread(&env_, nullptr) == JNI_OK) {
                attached_ = true;
            } else {
                env_ = nullptr;
            }
        } else if (result != JNI_OK) {
            env_ = nullptr;
        }
    }

    ~JniEnvironment() {
        if (attached_) {
            javaVm->DetachCurrentThread();
        }
    }

    JNIEnv* get() const { return env_; }

private:
    JNIEnv* env_ = nullptr;
    bool attached_ = false;
};

static void setActivityReference(JNIEnv* env, jobject activity) {
    jobject replacement = env->NewGlobalRef(activity);
    std::lock_guard<std::mutex> lock(activityMutex);
    if (activityReference != nullptr) {
        env->DeleteGlobalRef(activityReference);
    }
    activityReference = replacement;
}

static jstring newJavaStringFromUtf8(JNIEnv* env, const std::string& value) {
    std::vector<jchar> utf16;
    utf16.reserve(value.size());
    for (size_t index = 0; index < value.size();) {
        const auto first = static_cast<unsigned char>(value[index]);
        uint32_t codePoint;
        size_t sequenceLength;
        if (first <= 0x7f) {
            codePoint = first;
            sequenceLength = 1;
        } else if (first >= 0xc2 && first <= 0xdf) {
            codePoint = first & 0x1f;
            sequenceLength = 2;
        } else if (first >= 0xe0 && first <= 0xef) {
            codePoint = first & 0x0f;
            sequenceLength = 3;
        } else if (first >= 0xf0 && first <= 0xf4) {
            codePoint = first & 0x07;
            sequenceLength = 4;
        } else {
            LOGE("Discord SDK returned invalid UTF-8 for a Java callback.");
            return nullptr;
        }

        if (index + sequenceLength > value.size()) {
            LOGE("Discord SDK returned truncated UTF-8 for a Java callback.");
            return nullptr;
        }
        for (size_t offset = 1; offset < sequenceLength; ++offset) {
            const auto next = static_cast<unsigned char>(value[index + offset]);
            if ((next & 0xc0) != 0x80) {
                LOGE("Discord SDK returned invalid UTF-8 for a Java callback.");
                return nullptr;
            }
            codePoint = (codePoint << 6) | (next & 0x3f);
        }
        if ((sequenceLength == 2 && codePoint < 0x80) ||
            (sequenceLength == 3 && codePoint < 0x800) ||
            (sequenceLength == 4 && codePoint < 0x10000) ||
            (codePoint >= 0xd800 && codePoint <= 0xdfff) ||
            codePoint > 0x10ffff) {
            LOGE("Discord SDK returned non-canonical UTF-8 for a Java callback.");
            return nullptr;
        }

        if (codePoint <= 0xffff) {
            utf16.push_back(static_cast<jchar>(codePoint));
        } else {
            codePoint -= 0x10000;
            utf16.push_back(static_cast<jchar>(0xd800 + (codePoint >> 10)));
            utf16.push_back(static_cast<jchar>(0xdc00 + (codePoint & 0x3ff)));
        }
        index += sequenceLength;
    }

    if (utf16.size() > static_cast<size_t>(std::numeric_limits<jsize>::max())) {
        LOGE("Discord SDK string is too long for a Java callback.");
        return nullptr;
    }
    static constexpr jchar emptyString = 0;
    return env->NewString(
        utf16.empty() ? &emptyString : utf16.data(),
        static_cast<jsize>(utf16.size())
    );
}

static void notifyActivity(const char* methodName, const char* signature,
                           const std::vector<std::string>& arguments) {
    JniEnvironment jni;
    JNIEnv* env = jni.get();
    if (env == nullptr) {
        LOGE("Unable to attach callback thread to the JVM.");
        return;
    }

    jobject activity = nullptr;
    {
        std::lock_guard<std::mutex> lock(activityMutex);
        if (activityReference != nullptr) {
            activity = env->NewLocalRef(activityReference);
        }
    }
    if (activity == nullptr) {
        return;
    }

    jclass activityClass = env->GetObjectClass(activity);
    jmethodID method = activityClass == nullptr
        ? nullptr
        : env->GetMethodID(activityClass, methodName, signature);
    if (method == nullptr) {
        LOGE("Missing Java callback: %s", methodName);
    } else {
        std::vector<jstring> values;
        std::vector<jvalue> methodArguments(arguments.size());
        values.reserve(arguments.size());
        for (size_t index = 0; index < arguments.size(); ++index) {
            jstring value = newJavaStringFromUtf8(env, arguments[index]);
            if (value == nullptr || env->ExceptionCheck()) {
                LOGE("Unable to convert callback argument %zu for %s.", index, methodName);
                for (jstring existingValue : values) {
                    if (existingValue != nullptr) {
                        env->DeleteLocalRef(existingValue);
                    }
                }
                if (env->ExceptionCheck()) {
                    env->ExceptionDescribe();
                    env->ExceptionClear();
                }
                env->DeleteLocalRef(activityClass);
                env->DeleteLocalRef(activity);
                return;
            }
            values.push_back(value);
            methodArguments[index].l = value;
        }
        env->CallVoidMethodA(
            activity,
            method,
            methodArguments.empty() ? nullptr : methodArguments.data()
        );
        for (jstring value : values) {
            if (value != nullptr) {
                env->DeleteLocalRef(value);
            }
        }
        if (env->ExceptionCheck()) {
            env->ExceptionDescribe();
            env->ExceptionClear();
        }
    }

    if (activityClass != nullptr) {
        env->DeleteLocalRef(activityClass);
    }
    env->DeleteLocalRef(activity);
}

static void recordNativeDiagnostic(const char* message) {
    LOGI("%s", message);
    notifyActivity(
        "onNativeDiagnostic",
        "(Ljava/lang/String;)V",
        {message}
    );
}

static std::string safeRedirectUriForLog(const std::string& redirectUri) {
    const size_t queryStart = redirectUri.find('?');
    if (queryStart == std::string::npos) {
        return redirectUri;
    }

    return redirectUri.substr(0, queryStart) + "?[query redacted]";
}

static void logClientResult(
        const char* step,
        const discordpp::ClientResult& result) {
    std::ostringstream message;
    message << step
            << " callback_invoked=true"
            << " successful=" << (result.Successful() ? "true" : "false")
            << " type=" << static_cast<int>(result.Type())
            << " error_code=" << result.ErrorCode()
            << " error=\"" << result.Error() << "\"";
    recordNativeDiagnostic(message.str().c_str());
}

static void notifyAuthorizationError(const std::string& message) {
    authorizationInProgress = false;
    notifyActivity(
        "onDiscordAuthError",
        "(Ljava/lang/String;)V",
        {message}
    );
}

static void logClientError(const char* operation,
                           const discordpp::ClientResult& result) {
    LOGE(
        "%s failed (type=%d, code=%d): %s",
        operation,
        static_cast<int>(result.Type()),
        result.ErrorCode(),
        result.Error().c_str()
    );
}

static void connectAuthenticatedClient(
    const std::shared_ptr<discordpp::Client>& client) {
    discordpp::Client* clientPointer = client.get();
    client->SetStatusChangedCallback(
        [clientPointer](discordpp::Client::Status status,
                        discordpp::Client::Error,
                        int32_t errorDetail) {
            LOGI(
                "Discord SDK connection status changed to %d (detail=%d).",
                static_cast<int>(status),
                errorDetail
            );
            if (status != discordpp::Client::Status::Ready) {
                return;
            }

            const std::optional<discordpp::UserHandle> user =
                clientPointer->GetCurrentUserV2();
            if (!user.has_value()) {
                notifyAuthorizationError(
                    "Discord connected, but the authenticated profile was unavailable."
                );
                return;
            }

            const std::string username = user->Username();
            const std::string globalName = user->GlobalName().value_or("");
            const std::string displayName = globalName.empty()
                ? user->DisplayName()
                : globalName;
            const std::string avatarUrl = user->AvatarUrl(
                discordpp::UserHandle::AvatarType::Png,
                discordpp::UserHandle::AvatarType::Png
            );
            const std::string userId = std::to_string(user->Id());
            authorizationInProgress = false;
            notifyActivity(
                "onDiscordAuthenticated",
                "(Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)V",
                {displayName, username, avatarUrl, userId}
            );
        }
    );
    client->Connect();
}

extern "C"
JNIEXPORT jint JNICALL JNI_OnLoad(JavaVM* vm, void*) {
    javaVm = vm;
    return JNI_VERSION_1_6;
}

extern "C"
JNIEXPORT jboolean JNICALL
Java_com_hridoyksa_halkaboroloxrpc_MainActivity_nativeStart(
        JNIEnv* env,
        jobject activity,
        jstring applicationId) try {

    LOGI("step=nativeStart phase=entered");
    recordNativeDiagnostic("step=activity_global_ref phase=before");
    setActivityReference(env, activity);
    recordNativeDiagnostic("step=activity_global_ref phase=after");
    std::lock_guard<std::mutex> lock(clientMutex);

    if (discordClient != nullptr) {
        recordNativeDiagnostic("step=nativeStart phase=after_existing_client");
        return JNI_TRUE;
    }

    recordNativeDiagnostic("step=application_id.parse phase=before");
    const char* chars =
        env->GetStringUTFChars(applicationId, nullptr);

    if (chars == nullptr) {
        LOGE("step=application_id.parse phase=failed reason=GetStringUTFChars");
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
        LOGE("step=application_id.parse phase=failed reason=zero_id");
        return JNI_FALSE;
    }
    std::ostringstream applicationIdDiagnostic;
    applicationIdDiagnostic << "step=application_id.parse value=" << appId;
    recordNativeDiagnostic(applicationIdDiagnostic.str().c_str());
    recordNativeDiagnostic("step=application_id.parse phase=after");

    recordNativeDiagnostic("step=discord_client.create phase=before");
    discordClient =
        std::make_shared<discordpp::Client>();
    recordNativeDiagnostic("step=discord_client.create phase=after");

    recordNativeDiagnostic("step=discord_client.AddLogCallback phase=before");
    discordClient->AddLogCallback(
        [](std::string message, discordpp::LoggingSeverity severity) {
            if (severity == discordpp::LoggingSeverity::Error) {
                LOGE("[Discord SDK] %s", message.c_str());
            } else if (severity == discordpp::LoggingSeverity::Warning) {
                LOGW("[Discord SDK] %s", message.c_str());
            } else {
                LOGI("[Discord SDK] %s", message.c_str());
            }
        },
        discordpp::LoggingSeverity::Info
    );
    recordNativeDiagnostic("step=discord_client.AddLogCallback phase=after");

    recordNativeDiagnostic("step=discord_client.SetApplicationId phase=before");
    discordClient->SetApplicationId(appId);
    const uint64_t clientApplicationId = discordClient->GetApplicationId();
    std::ostringstream clientApplicationIdDiagnostic;
    clientApplicationIdDiagnostic
        << "step=discord_client.SetApplicationId phase=after client_id="
        << clientApplicationId;
    recordNativeDiagnostic(clientApplicationIdDiagnostic.str().c_str());

    LOGI("Discord RPC initialized");

    return JNI_TRUE;
} catch (const std::exception& error) {
    LOGE("Discord SDK initialization failed: %s", error.what());
    return JNI_FALSE;
} catch (...) {
    LOGE("Discord SDK initialization failed with an unknown exception.");
    return JNI_FALSE;
}

extern "C"
JNIEXPORT jboolean JNICALL
Java_com_hridoyksa_halkaboroloxrpc_MainActivity_nativeRestoreSession(
        JNIEnv* env,
        jobject,
        jstring accessTokenValue,
        jstring refreshTokenValue,
        jlong expiresAtMillis,
        jint tokenTypeValue) {

    std::shared_ptr<discordpp::Client> client;

    {
        std::lock_guard<std::mutex> lock(clientMutex);
        client = discordClient;
    }

    if (client == nullptr ||
        accessTokenValue == nullptr ||
        refreshTokenValue == nullptr) {
        LOGE("Session restore failed: invalid client or token.");
        return JNI_FALSE;
    }

    const char* accessChars =
        env->GetStringUTFChars(accessTokenValue, nullptr);

    if (accessChars == nullptr) {
        return JNI_FALSE;
    }

    const char* refreshChars =
        env->GetStringUTFChars(refreshTokenValue, nullptr);

    if (refreshChars == nullptr) {
        env->ReleaseStringUTFChars(accessTokenValue, accessChars);
        return JNI_FALSE;
    }

    std::string accessToken(accessChars);
    std::string refreshToken(refreshChars);

    env->ReleaseStringUTFChars(accessTokenValue, accessChars);
    env->ReleaseStringUTFChars(refreshTokenValue, refreshChars);

    if (accessToken.empty() || refreshToken.empty()) {
        LOGE("Session restore failed: empty token.");
        return JNI_FALSE;
    }

    authorizationInProgress = true;

    auto updateAndConnect =
        [client](std::string token,
                 discordpp::AuthorizationTokenType tokenType) {

        client->UpdateToken(
            tokenType,
            std::move(token),
            [client](discordpp::ClientResult result) {
                logClientResult("step=restore.UpdateToken", result);

                if (!result.Successful()) {
                    authorizationInProgress = false;
                    logClientError("Session restore UpdateToken", result);
                    notifyAuthorizationError(
                        "Saved Discord session could not be restored."
                    );
                    return;
                }

                recordNativeDiagnostic(
                    "step=restore.Connect phase=before"
                );
                connectAuthenticatedClient(client);
                recordNativeDiagnostic(
                    "step=restore.Connect phase=after"
                );
            }
        );
    };

    const auto nowMillis =
        std::chrono::duration_cast<std::chrono::milliseconds>(
            std::chrono::system_clock::now().time_since_epoch()
        ).count();

    if (expiresAtMillis > nowMillis) {
        recordNativeDiagnostic(
            "step=restore.session using_saved_access_token"
        );

        updateAndConnect(
            std::move(accessToken),
            static_cast<discordpp::AuthorizationTokenType>(
                tokenTypeValue
            )
        );
    } else {
        recordNativeDiagnostic(
            "step=restore.session refreshing_expired_access_token"
        );

        client->RefreshToken(
            client->GetApplicationId(),
            refreshToken,
            [client, updateAndConnect](
                discordpp::ClientResult result,
                std::string newAccessToken,
                std::string newRefreshToken,
                discordpp::AuthorizationTokenType newTokenType,
                int32_t expiresIn,
                std::string
            ) {
                logClientResult("step=restore.RefreshToken", result);

                if (!result.Successful() ||
                    newAccessToken.empty() ||
                    newRefreshToken.empty()) {

                    authorizationInProgress = false;
                    logClientError("Session restore RefreshToken", result);

                    notifyAuthorizationError(
                        "Discord session expired. Please connect again."
                    );
                    return;
                }

                notifyActivity(
                    "onDiscordTokensReceived",
                    "(Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)V",
                    {
                        newAccessToken,
                        newRefreshToken,
                        std::to_string(expiresIn),
                        std::to_string(
                            static_cast<int32_t>(newTokenType)
                        )
                    }
                );

                updateAndConnect(
                    std::move(newAccessToken),
                    newTokenType
                );
            }
        );
    }

    return JNI_TRUE;
}

extern "C"
JNIEXPORT jboolean JNICALL
Java_com_hridoyksa_halkaboroloxrpc_MainActivity_nativeUpdateActivityReference(
        JNIEnv* env,
        jobject activity) {
    std::lock_guard<std::mutex> lock(clientMutex);
    if (discordClient == nullptr) {
        return JNI_FALSE;
    }

    setActivityReference(env, activity);
    return JNI_TRUE;
}

extern "C"
JNIEXPORT jboolean JNICALL
Java_com_hridoyksa_halkaboroloxrpc_MainActivity_nativeRunCallbacks(
        JNIEnv*,
        jobject) {
    const bool logTick = firstCallbackPumpTick.exchange(false);
    if (logTick) {
        recordNativeDiagnostic("step=nativeRunCallbacks phase=before");
    }
    try {
        discordpp::RunCallbacks();
        if (logTick) {
            recordNativeDiagnostic("step=nativeRunCallbacks phase=after");
        }
        return JNI_TRUE;
    } catch (const std::exception& error) {
        LOGE("Discord callback processing failed: %s", error.what());
    } catch (...) {
        LOGE("Discord callback processing failed with an unknown exception.");
    }

    return JNI_FALSE;
}

extern "C"
JNIEXPORT jboolean JNICALL
Java_com_hridoyksa_halkaboroloxrpc_DiscordKeepAliveService_nativeRunCallbacksService(
        JNIEnv*,
        jobject) {
    try {
        discordpp::RunCallbacks();
        return JNI_TRUE;
    } catch (const std::exception& error) {
        LOGE("Service callback processing failed: %s", error.what());
    } catch (...) {
        LOGE("Service callback processing failed with an unknown exception.");
    }

    return JNI_FALSE;
}

extern "C"
JNIEXPORT jboolean JNICALL
Java_com_hridoyksa_halkaboroloxrpc_DiscordKeepAliveService_nativeClearPresenceService(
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
Java_com_hridoyksa_halkaboroloxrpc_MainActivity_nativeAuthorize(
        JNIEnv*,
        jobject) try {
    recordNativeDiagnostic("step=nativeAuthorize phase=entered");
    std::lock_guard<std::mutex> lock(clientMutex);

    if (discordClient == nullptr || authorizationInProgress.exchange(true)) {
        recordNativeDiagnostic(
            "step=nativeAuthorize phase=refused reason=no_client_or_auth_in_progress"
        );
        return JNI_FALSE;
    }

    recordNativeDiagnostic("step=CreateAuthorizationCodeVerifier phase=before");
    auto verifier = std::make_shared<discordpp::AuthorizationCodeVerifier>(
        discordClient->CreateAuthorizationCodeVerifier()
    );
    recordNativeDiagnostic("step=CreateAuthorizationCodeVerifier phase=after");

    recordNativeDiagnostic("step=AuthorizationArgs.configure phase=before");
    discordpp::AuthorizationArgs args;
    const uint64_t authorizationClientId = discordClient->GetApplicationId();
    args.SetClientId(authorizationClientId);
    const std::string scopes = discordpp::Client::GetDefaultPresenceScopes();
    args.SetScopes(scopes);
    std::ostringstream requestedScopes;
    requestedScopes << "step=authorization.args"
                    << " client_id=" << authorizationClientId
                    << " scopes=\"" << scopes << "\""
                    << " integration_type=unset"
                    << " pkce_challenge_set=true";
    recordNativeDiagnostic(requestedScopes.str().c_str());
    args.SetCodeChallenge(verifier->Challenge());
    recordNativeDiagnostic("step=AuthorizationArgs.configure phase=after");

    auto client = discordClient;
    std::ostringstream authorizationRequest;
    authorizationRequest << "step=authorization.request redirect_uri="
                         << kExpectedRedirectUri;
    recordNativeDiagnostic(authorizationRequest.str().c_str());
    recordNativeDiagnostic("step=discordClient.Authorize phase=before");
    client->Authorize(
        std::move(args),
        [client, verifier](discordpp::ClientResult result,
                           std::string code,
                           std::string redirectUri) {
            logClientResult(
                "step=discord_authorization",
                result
            );
            std::ostringstream callbackData;
            callbackData << "step=discord_authorization.callback_data"
                         << " code_empty=" << (code.empty() ? "true" : "false")
                         << " redirect_uri_empty=" << (redirectUri.empty() ? "true" : "false")
                         << " redirect_uri=\""
                         << safeRedirectUriForLog(redirectUri) << "\"";
            recordNativeDiagnostic(callbackData.str().c_str());
            const bool resultSuccessful = result.Successful();
            const bool codeEmpty = code.empty();
            const bool redirectUriEmpty = redirectUri.empty();
            if (!resultSuccessful || codeEmpty || redirectUriEmpty) {
                std::ostringstream condition;
                condition << "step=discord_authorization.condition_failed"
                          << " result_unsuccessful=" << (!resultSuccessful ? "true" : "false")
                          << " code_empty=" << (codeEmpty ? "true" : "false")
                          << " redirect_uri_empty=" << (redirectUriEmpty ? "true" : "false");
                recordNativeDiagnostic(condition.str().c_str());
                logClientError("Discord OAuth authorization", result);
                notifyAuthorizationError("Discord authorization was not completed.");
                return;
            }

            LOGI("step=discord_authorization.callback phase=success");
            if (redirectUri != kExpectedRedirectUri) {
                LOGW(
                    "Discord returned an unexpected OAuth redirect URI; verify the registered URI."
                );
            } else {
                LOGI("Discord returned the configured OAuth redirect URI.");
            }

                        recordNativeDiagnostic("step=discord.GetToken phase=before");
            client->GetToken(
                client->GetApplicationId(),
                code,
                verifier->Verifier(),
                redirectUri,
                [client](discordpp::ClientResult tokenResult,
                         std::string accessToken,
                         std::string refreshToken,
                         discordpp::AuthorizationTokenType tokenType,
                         int32_t expiresIn,
                         std::string) {
                    logClientResult(
                        "step=discord.GetToken",
                        tokenResult
                    );

                    const bool tokenSuccessful = tokenResult.Successful();
                    const bool accessTokenEmpty = accessToken.empty();
                    const bool refreshTokenEmpty = refreshToken.empty();

                    std::ostringstream tokenData;
                    tokenData << "step=discord.GetToken.callback_data"
                              << " access_token_empty="
                              << (accessTokenEmpty ? "true" : "false")
                              << " refresh_token_empty="
                              << (refreshTokenEmpty ? "true" : "false")
                              << " expires_in=" << expiresIn;

                    recordNativeDiagnostic(tokenData.str().c_str());

                    if (!tokenSuccessful || accessTokenEmpty ||
                        refreshTokenEmpty) {
                        std::ostringstream condition;
                        condition << "step=discord.GetToken.condition_failed"
                                  << " result_unsuccessful="
                                  << (!tokenSuccessful ? "true" : "false")
                                  << " access_token_empty="
                                  << (accessTokenEmpty ? "true" : "false")
                                  << " refresh_token_empty="
                                  << (refreshTokenEmpty ? "true" : "false");

                        recordNativeDiagnostic(condition.str().c_str());

                        logClientError(
                            "Discord OAuth token exchange",
                            tokenResult
                        );

                        notifyAuthorizationError(
                            "Discord could not exchange the authorization code."
                        );
                        return;
                    }

                    notifyActivity(
                        "onDiscordTokensReceived",
                        "(Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)V",
                        {
                            accessToken,
                            refreshToken,
                            std::to_string(expiresIn),
                            std::to_string(static_cast<int32_t>(tokenType))
                        }
                    );

                    recordNativeDiagnostic("step=discord.UpdateToken phase=before");

                    client->UpdateToken(
                        tokenType,
                        std::move(accessToken),
                        [client](discordpp::ClientResult updateResult) {
                            logClientResult(
                                "step=discord.UpdateToken",
                                updateResult
                            );

                            if (!updateResult.Successful()) {
                                logClientError(
                                    "Discord token update",
                                    updateResult
                                );

                                notifyAuthorizationError(
                                    "Discord could not set the authentication token."
                                );
                                return;
                            }

                            recordNativeDiagnostic("step=discord.Connect phase=before");
                            connectAuthenticatedClient(client);
                            recordNativeDiagnostic("step=discord.Connect phase=after");
                        }
                    );
                }
            );
        }
    );

    recordNativeDiagnostic("step=discordClient.Authorize phase=after");

    return JNI_TRUE;
} catch (const std::exception& error) {
    authorizationInProgress = false;
    LOGE("Unable to start Discord authorization: %s", error.what());
    return JNI_FALSE;
} catch (...) {
    authorizationInProgress = false;
    LOGE("Unable to start Discord authorization due to an unknown exception.");
    return JNI_FALSE;
}


extern "C"
JNIEXPORT jboolean JNICALL
Java_com_hridoyksa_halkaboroloxrpc_MainActivity_nativeUpdatePresence(
        JNIEnv* env,
        jobject,
        jstring gameName,
        jstring details,
        jstring state,
        jstring largeImage,
        jstring smallImage,
        jstring activityTypeName) {

    recordNativeDiagnostic("step=UpdateRichPresence entered");

    std::lock_guard<std::mutex> lock(clientMutex);

    if (discordClient == nullptr) {
        recordNativeDiagnostic("step=UpdateRichPresence failed reason=null_client");
        return JNI_FALSE;
    }

        const char* gameChars = env->GetStringUTFChars(gameName, nullptr);
    const char* detailChars = env->GetStringUTFChars(details, nullptr);
    const char* stateChars = env->GetStringUTFChars(state, nullptr);
    const char* activityTypeChars =
            env->GetStringUTFChars(activityTypeName, nullptr);

    const char* largeImageChars = largeImage
            ? env->GetStringUTFChars(largeImage, nullptr) : nullptr;

    const char* smallImageChars = smallImage
            ? env->GetStringUTFChars(smallImage, nullptr) : nullptr;

    if (!gameChars || !detailChars || !stateChars || !activityTypeChars) {
        if (gameChars) env->ReleaseStringUTFChars(gameName, gameChars);
        if (detailChars) env->ReleaseStringUTFChars(details, detailChars);
        if (stateChars) env->ReleaseStringUTFChars(state, stateChars);
        if (activityTypeChars) env->ReleaseStringUTFChars(activityTypeName, activityTypeChars);
        if (largeImageChars) env->ReleaseStringUTFChars(largeImage, largeImageChars);
        if (smallImageChars) env->ReleaseStringUTFChars(smallImage, smallImageChars);
        return JNI_FALSE;
    }

    std::string game(gameChars);
    std::string detail(detailChars);
    std::string currentState(stateChars);
    std::string activityTypeValue(activityTypeChars);

    std::string largeImageUrl =
            largeImageChars ? largeImageChars : "";

    std::string smallImageUrl =
            smallImageChars ? smallImageChars : "";

    env->ReleaseStringUTFChars(gameName, gameChars);
    env->ReleaseStringUTFChars(details, detailChars);
    env->ReleaseStringUTFChars(state, stateChars);
    env->ReleaseStringUTFChars(activityTypeName, activityTypeChars);

    if (largeImageChars) {
        env->ReleaseStringUTFChars(largeImage, largeImageChars);
    }

    if (smallImageChars) {
        env->ReleaseStringUTFChars(smallImage, smallImageChars);
    }

    if (game.empty()) {
        return JNI_FALSE;
    }

    discordpp::Activity activity;

if (activityTypeValue == "Streaming") {
    activity.SetType(discordpp::ActivityTypes::Streaming);
} else if (activityTypeValue == "Listening") {
    activity.SetType(discordpp::ActivityTypes::Listening);
} else if (activityTypeValue == "Watching") {
    activity.SetType(discordpp::ActivityTypes::Watching);
} else if (activityTypeValue == "Competing") {
    activity.SetType(discordpp::ActivityTypes::Competing);
} else {
    activity.SetType(discordpp::ActivityTypes::Playing);
}

// Platform appears after Playing
activity.SetName(game);

// Highlight the game title in the activity card
if (detail.size() >= 2) {
    activity.SetDetails(detail);
}

// Display game details instead of platform in member status
activity.SetStatusDisplayType(
    discordpp::StatusDisplayTypes::Name
);

// Start elapsed-time counter
discordpp::ActivityTimestamps timestamps;
const auto now = std::chrono::system_clock::now();
const auto startSeconds =
        std::chrono::duration_cast<std::chrono::seconds>(
                now.time_since_epoch()
        ).count();

timestamps.SetStart(static_cast<uint64_t>(startSeconds));
activity.SetTimestamps(timestamps);

if (currentState.size() >= 2) {
    activity.SetState(currentState);
}

    // Set Cloudinary images
    discordpp::ActivityAssets assets;

    if (!largeImageUrl.empty()) {
        assets.SetLargeImage(largeImageUrl);
    }

    if (!smallImageUrl.empty()) {
        assets.SetSmallImage(smallImageUrl);
    }

    if (!largeImageUrl.empty() || !smallImageUrl.empty()) {
        activity.SetAssets(assets);
    }

    recordNativeDiagnostic("step=UpdateRichPresence calling_sdk");

    discordClient->UpdateRichPresence(
        activity,
        [](discordpp::ClientResult result) {
            logClientResult("step=UpdateRichPresence", result);

            if (result.Successful()) {
                LOGI("Rich Presence confirmed successful by Discord SDK.");
                recordNativeDiagnostic("step=UpdateRichPresence result=SUCCESS");

                notifyActivity(
                    "onNativePresenceResult",
                    "(Ljava/lang/String;)V",
                    {"SUCCESS"}
                );
            } else {
                LOGE("Rich Presence failed: %s", result.Error().c_str());
                recordNativeDiagnostic("step=UpdateRichPresence result=FAILED");

                notifyActivity(
                    "onNativePresenceResult",
                    "(Ljava/lang/String;)V",
                    {"FAILED"}
                );
            }
        }
    );

    recordNativeDiagnostic("step=UpdateRichPresence sdk_call_returned");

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
        JNIEnv* env,
        jobject) {

    {
        std::lock_guard<std::mutex> lock(clientMutex);

        if (discordClient != nullptr) {
            discordClient->ClearRichPresence();
        }
    }

    {
        std::lock_guard<std::mutex> lock(clientMutex);
        discordClient.reset();
    }

    {
        std::lock_guard<std::mutex> lock(activityMutex);
        if (activityReference != nullptr) {
            env->DeleteGlobalRef(activityReference);
            activityReference = nullptr;
        }
    }

    authorizationInProgress = false;
    LOGI("Discord RPC stopped.");

    return JNI_TRUE;
}
