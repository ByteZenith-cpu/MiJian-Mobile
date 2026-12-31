#include <jni.h>
#include "rime_api.h"

static RimeApi *api;
static RimeSessionId session;

JNIEXPORT jboolean JNICALL Java_fun_mijian_ime_Pinyin_start(JNIEnv *env, jclass type, jstring path) {
    api = rime_get_api();
    RIME_STRUCT(RimeTraits, traits);
    const char *dir = (*env)->GetStringUTFChars(env, path, NULL);
    traits.shared_data_dir = dir;
    traits.user_data_dir = dir;
    traits.app_name = "rime.mijian";
    traits.min_log_level = 2;
    traits.log_dir = "";
    api->setup(&traits);
    api->initialize(&traits);
    (*env)->ReleaseStringUTFChars(env, path, dir);
    if (api->start_maintenance(False)) api->join_maintenance_thread();
    session = api->create_session();
    return session && api->select_schema(session, "luna_pinyin_simp");
}

static void put(JNIEnv *env, jobjectArray result, int index, const char *text) {
    if (!text) return;
    jstring value = (*env)->NewStringUTF(env, text);
    (*env)->SetObjectArrayElement(env, result, index, value);
    (*env)->DeleteLocalRef(env, value);
}

// Result contains committed text, raw spelling and the current page.
JNIEXPORT jobjectArray JNICALL Java_fun_mijian_ime_Pinyin_step(JNIEnv *env, jclass type, jint key) {
    if (key == 0) api->clear_composition(session);
    else if (key < 0) api->select_candidate(session, -key - 1);
    else api->process_key(session, key, 0);
    RIME_STRUCT(RimeContext, context);
    RIME_STRUCT(RimeCommit, commit);
    Bool valid = api->get_context(session, &context);
    int count = valid ? context.menu.num_candidates : 0;
    jobjectArray result = (*env)->NewObjectArray(env, count + 2, (*env)->FindClass(env, "java/lang/String"), NULL);
    if (api->get_commit(session, &commit)) {
        put(env, result, 0, commit.text);
        api->free_commit(&commit);
    }
    put(env, result, 1, api->get_input(session));
    for (int i = 0; i < count; i++)
        put(env, result, i + 2, context.menu.candidates[i].text);
    if (valid) api->free_context(&context);
    return result;
}
