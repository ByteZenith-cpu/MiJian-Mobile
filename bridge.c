#include <jni.h>
#include "rime_api.h"

// ART searches dependencies for JNI_OnLoad. Trime's entry point requires
// its own Java classes, while this bridge only uses the Rime C API.
JNIEXPORT jint JNICALL JNI_OnLoad(JavaVM *vm, void *reserved) {
    return JNI_VERSION_1_6;
}

JNIEXPORT void JNICALL JNI_OnUnload(JavaVM *vm, void *reserved) {}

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
    return session != 0;
}

JNIEXPORT jboolean JNICALL Java_fun_mijian_ime_Pinyin_choose(JNIEnv *env, jclass type, jstring file, jstring schema) {
    const char *path = (*env)->GetStringUTFChars(env, file, NULL);
    const char *name = (*env)->GetStringUTFChars(env, schema, NULL);
    Bool ok = api->deploy_schema(path) && api->select_schema(session, name);
    if (ok) api->set_option(session, "simplification", True);
    (*env)->ReleaseStringUTFChars(env, schema, name);
    (*env)->ReleaseStringUTFChars(env, file, path);
    return ok;
}

static void put(JNIEnv *env, jobjectArray result, int index, const char *text) {
    if (!text) return;
    jstring value = (*env)->NewStringUTF(env, text);
    (*env)->SetObjectArrayElement(env, result, index, value);
    (*env)->DeleteLocalRef(env, value);
}

// Only requested for a partial full-pinyin selection.
JNIEXPORT jstring JNICALL Java_fun_mijian_ime_Pinyin_preedit(JNIEnv *env, jclass type) {
    RIME_STRUCT(RimeContext, ctx);
    if (!api->get_context(session, &ctx)) return NULL;
    const char *text = ctx.composition.preedit;
    jstring result = text ? (*env)->NewStringUTF(env, text) : NULL;
    api->free_context(&ctx);
    return result;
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

JNIEXPORT jobjectArray JNICALL Java_fun_mijian_ime_Pinyin_candidates(JNIEnv *env, jclass type) {
    jobjectArray result = (*env)->NewObjectArray(env, 60, (*env)->FindClass(env, "java/lang/String"), NULL);
    RimeCandidateListIterator it = {0};
    if (RIME_API_AVAILABLE(api, candidate_list_end) && api->candidate_list_begin(session, &it)) {
        for (int n=0; n<60 && api->candidate_list_next(&it); n++)
            if (it.index>=0 && it.index<60) put(env, result, it.index, it.candidate.text);
        api->candidate_list_end(&it);
    }
    return result;
}
