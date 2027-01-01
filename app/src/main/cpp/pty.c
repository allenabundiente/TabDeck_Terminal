/*
 * Minimal PTY bridge for Omarchy-Tab.
 * Opens a pseudo terminal, forks, and execs the given binary with argv/env.
 * Built as libpty.so for arm64-v8a and shipped in jniLibs.
 */
#include <jni.h>
#include <errno.h>
#include <fcntl.h>
#include <signal.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/ioctl.h>
#include <sys/wait.h>
#include <unistd.h>
#include <linux/tty.h>

static int g_master = -1;
static pid_t g_child = -1;

static char *dup_jstring(JNIEnv *env, jstring value) {
    if (value == NULL) return NULL;
    const char *chars = (*env)->GetStringUTFChars(env, value, NULL);
    if (chars == NULL) return NULL;
    char *copy = strdup(chars);
    (*env)->ReleaseStringUTFChars(env, value, chars);
    return copy;
}

static void free_array(char **items, int count) {
    if (items == NULL) return;
    for (int i = 0; i < count; i++) {
        free(items[i]);
    }
    free(items);
}

JNIEXPORT jint JNICALL
Java_com_tabdeck_omarchy_terminal_NativePty_open(JNIEnv *env, jclass clazz,
        jstring exePath, jobjectArray argvArr, jobjectArray envArr,
        jstring cwdStr, jint rows, jint cols) {
    (void)clazz;
    int master = open("/dev/ptmx", O_RDWR | O_NOCTTY | O_CLOEXEC);
    if (master < 0) return -1;

    int unlock = 0;
    if (ioctl(master, TIOCSPTLCK, &unlock) != 0) {
        close(master);
        return -1;
    }
    int ptyNumber = 0;
    if (ioctl(master, TIOCGPTN, &ptyNumber) != 0) {
        close(master);
        return -1;
    }
    char slavePath[64];
    snprintf(slavePath, sizeof(slavePath), "/dev/pts/%d", ptyNumber);

    struct winsize ws;
    memset(&ws, 0, sizeof(ws));
    ws.ws_row = (unsigned short)(rows > 0 ? rows : 24);
    ws.ws_col = (unsigned short)(cols > 0 ? cols : 80);
    ioctl(master, TIOCSWINSZ, &ws);

    char *exe = dup_jstring(env, exePath);
    char *cwd = dup_jstring(env, cwdStr);

    int argc = argvArr != NULL ? (*env)->GetArrayLength(env, argvArr) : 0;
    if (argc > 63) argc = 63;
    char **argv = calloc((size_t)argc + 1, sizeof(char *));
    for (int i = 0; i < argc; i++) {
        jstring item = (jstring)(*env)->GetObjectArrayElement(env, argvArr, i);
        argv[i] = dup_jstring(env, item);
        (*env)->DeleteLocalRef(env, item);
    }

    int envc = envArr != NULL ? (*env)->GetArrayLength(env, envArr) : 0;
    if (envc > 127) envc = 127;
    char **envp = calloc((size_t)envc + 1, sizeof(char *));
    for (int i = 0; i < envc; i++) {
        jstring item = (jstring)(*env)->GetObjectArrayElement(env, envArr, i);
        envp[i] = dup_jstring(env, item);
        (*env)->DeleteLocalRef(env, item);
    }

    if (exe == NULL || argv == NULL || envp == NULL) {
        free(exe);
        free(cwd);
        free_array(argv, argc);
        free_array(envp, envc);
        close(master);
        return -1;
    }

    pid_t pid = fork();
    if (pid < 0) {
        free(exe);
        free(cwd);
        free_array(argv, argc);
        free_array(envp, envc);
        close(master);
        return -1;
    }

    if (pid == 0) {
        setsid();
        int slave = open(slavePath, O_RDWR);
        if (slave < 0) _exit(126);
        ioctl(slave, TIOCSCTTY, 0);
        dup2(slave, STDIN_FILENO);
        dup2(slave, STDOUT_FILENO);
        dup2(slave, STDERR_FILENO);
        if (slave > STDERR_FILENO) close(slave);
        close(master);
        if (cwd != NULL && cwd[0] != '\0') chdir(cwd);
        execve(exe, argv, envp);
        _exit(127);
    }

    free(exe);
    free(cwd);
    free_array(argv, argc);
    free_array(envp, envc);

    g_master = master;
    g_child = pid;
    return master;
}

JNIEXPORT jint JNICALL
Java_com_tabdeck_omarchy_terminal_NativePty_read(JNIEnv *env, jclass clazz,
        jint fd, jbyteArray buffer, jint length) {
    (void)clazz;
    if (length <= 0) return 0;
    if (length > 8192) length = 8192;
    char temp[8192];
    ssize_t n;
    do {
        n = read((int)fd, temp, (size_t)length);
    } while (n < 0 && errno == EINTR);
    if (n <= 0) return 0;
    (*env)->SetByteArrayRegion(env, buffer, 0, (jsize)n, (const jbyte *)temp);
    return (jint)n;
}

JNIEXPORT jint JNICALL
Java_com_tabdeck_omarchy_terminal_NativePty_write(JNIEnv *env, jclass clazz,
        jint fd, jbyteArray buffer, jint offset, jint length) {
    (void)clazz;
    if (length <= 0) return 0;
    char *temp = malloc((size_t)length);
    if (temp == NULL) return -1;
    (*env)->GetByteArrayRegion(env, buffer, offset, length, (jbyte *)temp);
    int written = 0;
    while (written < length) {
        ssize_t n;
        do {
            n = write((int)fd, temp + written, (size_t)(length - written));
        } while (n < 0 && errno == EINTR);
        if (n <= 0) {
            free(temp);
            return written > 0 ? written : -1;
        }
        written += (int)n;
    }
    free(temp);
    return written;
}

JNIEXPORT void JNICALL
Java_com_tabdeck_omarchy_terminal_NativePty_resize(JNIEnv *env, jclass clazz,
        jint fd, jint rows, jint cols) {
    (void)env;
    (void)clazz;
    struct winsize ws;
    memset(&ws, 0, sizeof(ws));
    ws.ws_row = (unsigned short)(rows > 0 ? rows : 24);
    ws.ws_col = (unsigned short)(cols > 0 ? cols : 80);
    ioctl((int)fd, TIOCSWINSZ, &ws);
    if (g_child > 0) kill(g_child, SIGWINCH);
}

JNIEXPORT jint JNICALL
Java_com_tabdeck_omarchy_terminal_NativePty_exitStatus(JNIEnv *env, jclass clazz,
        jint fd) {
    (void)env;
    (void)clazz;
    if (g_child <= 0) return -1;
    int status = 0;
    pid_t result;
    do {
        result = waitpid(g_child, &status, 0);
    } while (result < 0 && errno == EINTR);
    if (result < 0) return -1;
    g_child = -1;
    if (WIFEXITED(status)) return WEXITSTATUS(status);
    if (WIFSIGNALED(status)) return 128 + WTERMSIG(status);
    return -1;
}

JNIEXPORT void JNICALL
Java_com_tabdeck_omarchy_terminal_NativePty_close(JNIEnv *env, jclass clazz,
        jint fd) {
    (void)env;
    (void)clazz;
    if (fd >= 0) close((int)fd);
    if (fd == g_master) g_master = -1;
}
