#include <jni.h>
#include <android/log.h>

#include <cerrno>
#include <cstring>
#include <fcntl.h>
#include <string>
#include <unistd.h>

#include <sys/types.h>
#include <sys/wait.h>

#define LOG_TAG "MihomoBridge"

#define LOGE(...) \
    __android_log_print( \
        ANDROID_LOG_ERROR, \
        LOG_TAG, \
        __VA_ARGS__ \
    )

static bool setCloseOnExec(
    int fd,
    bool enabled
) {
    const int flags =
        fcntl(fd, F_GETFD);

    if (flags < 0) {
        return false;
    }

    int newFlags = flags;

    if (enabled) {
        newFlags |= FD_CLOEXEC;
    } else {
        newFlags &= ~FD_CLOEXEC;
    }

    return fcntl(
        fd,
        F_SETFD,
        newFlags
    ) == 0;
}

static bool redirectOutput(
    const char* workingDirectory
) {
    const std::string logPath =
        std::string(workingDirectory) +
        "/mihomo.log";

    const int logFd =
        open(
            logPath.c_str(),
            O_WRONLY |
                O_CREAT |
                O_TRUNC,
            0600
        );

    if (logFd < 0) {
        LOGE(
            "open mihomo.log failed: %s",
            strerror(errno)
        );
        return false;
    }

    if (dup2(logFd, STDOUT_FILENO) < 0) {
        LOGE(
            "redirect stdout failed: %s",
            strerror(errno)
        );
        close(logFd);
        return false;
    }

    if (dup2(logFd, STDERR_FILENO) < 0) {
        LOGE(
            "redirect stderr failed: %s",
            strerror(errno)
        );
        close(logFd);
        return false;
    }

    if (logFd != STDOUT_FILENO &&
        logFd != STDERR_FILENO) {
        close(logFd);
    }

    return true;
}

extern "C"
JNIEXPORT jint JNICALL
Java_com_reid_clash_NativeMihomoBridge_nativeStart(
    JNIEnv* env,
    jobject,
    jstring executablePath,
    jstring workingDirectory,
    jstring configPath,
    jint tunFd
) {
    if (executablePath == nullptr ||
        workingDirectory == nullptr ||
        configPath == nullptr ||
        tunFd < 0) {
        LOGE("Invalid nativeStart arguments");
        return -1;
    }

    const char* executable =
        env->GetStringUTFChars(
            executablePath,
            nullptr
        );

    const char* workDir =
        env->GetStringUTFChars(
            workingDirectory,
            nullptr
        );

    const char* config =
        env->GetStringUTFChars(
            configPath,
            nullptr
        );

    if (executable == nullptr ||
        workDir == nullptr ||
        config == nullptr) {
        LOGE("Unable to read Java strings");
        return -1;
    }

    const pid_t pid = fork();

    if (pid < 0) {
        LOGE(
            "fork failed: %s",
            strerror(errno)
        );

        env->ReleaseStringUTFChars(
            executablePath,
            executable
        );

        env->ReleaseStringUTFChars(
            workingDirectory,
            workDir
        );

        env->ReleaseStringUTFChars(
            configPath,
            config
        );

        return -1;
    }

    if (pid == 0) {
        /*
         * RuntimeConfigGenerator 必须写入：
         *
         * tun:
         *   file-descriptor: 126
         */
        constexpr int mihomoTunFd = 126;

        if (tunFd != mihomoTunFd) {
            if (dup2(
                    tunFd,
                    mihomoTunFd
                ) < 0) {
                LOGE(
                    "dup2 tun fd failed: %s",
                    strerror(errno)
                );
                _exit(120);
            }
        }

        if (!setCloseOnExec(
                mihomoTunFd,
                false
            )) {
            LOGE(
                "clear FD_CLOEXEC failed: %s",
                strerror(errno)
            );
            _exit(121);
        }

        if (chdir(workDir) != 0) {
            LOGE(
                "chdir failed: %s",
                strerror(errno)
            );
            _exit(122);
        }

        /*
         * 将 Mihomo 的 stdout/stderr 写入
         * files/corecfg/mihomo.log。
         */
        if (!redirectOutput(workDir)) {
            _exit(123);
        }

        execl(
            executable,
            executable,
            "-d",
            workDir,
            "-f",
            config,
            static_cast<char*>(nullptr)
        );

        LOGE(
            "execl Mihomo failed: %s",
            strerror(errno)
        );

        _exit(124);
    }

    env->ReleaseStringUTFChars(
        executablePath,
        executable
    );

    env->ReleaseStringUTFChars(
        workingDirectory,
        workDir
    );

    env->ReleaseStringUTFChars(
        configPath,
        config
    );

    return static_cast<jint>(pid);
}

extern "C"
JNIEXPORT jboolean JNICALL
Java_com_reid_clash_NativeMihomoBridge_nativeIsAlive(
    JNIEnv*,
    jobject,
    jint pid
) {
    if (pid <= 0) {
        return JNI_FALSE;
    }

    const int result =
        kill(
            static_cast<pid_t>(pid),
            0
        );

    return result == 0
        ? JNI_TRUE
        : JNI_FALSE;
}

extern "C"
JNIEXPORT void JNICALL
Java_com_reid_clash_NativeMihomoBridge_nativeStop(
    JNIEnv*,
    jobject,
    jint pid
) {
    if (pid <= 0) {
        return;
    }

    const pid_t child =
        static_cast<pid_t>(pid);

    kill(child, SIGTERM);

    for (int i = 0; i < 30; ++i) {
        int status = 0;

        const pid_t result =
            waitpid(
                child,
                &status,
                WNOHANG
            );

        if (result == child) {
            return;
        }

        usleep(100000);
    }

    kill(child, SIGKILL);

    int status = 0;

    waitpid(
        child,
        &status,
        0
    );
}