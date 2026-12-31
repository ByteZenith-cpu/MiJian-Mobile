from pathlib import Path
import os, subprocess, zipfile, shutil
import schemes
os.chdir(Path(__file__).parent)
sdk = Path(os.environ.get('MIJIAN_SDK','../../work/sdk')).resolve()
bc = sdk/'bcprov-jdk18on-1.87.jar'
tools = sdk/'android-15'
jar = sdk/'platform/android-35/android.jar'
jdk = Path(os.environ.get('JAVA_HOME','C:/Program Files/JetBrains/PyCharm Community Edition 2023.2.3/jbr'))
os.environ['JAVA_HOME'] = str(jdk)
os.environ['PATH'] = str(jdk/'bin') + ';' + os.environ['PATH']
def run(*args):
    subprocess.run(list(map(str,args)), check=True)

out = Path('build')
os.environ['ZIG_GLOBAL_CACHE_DIR'] = str((out/'zig').resolve())
assets = out/'assets'
libs = out/'lib/arm64-v8a'
for folder in [assets, libs, out/'classes']:
    folder.mkdir(parents=True, exist_ok=True)
with zipfile.ZipFile(sdk/'trime.apk') as package:
    package.extract('lib/arm64-v8a/librime_jni.so',out)
    for name in ['default.yaml','essay.txt','luna_pinyin.dict.yaml','luna_pinyin.schema.yaml','luna_pinyin_simp.schema.yaml','key_bindings.yaml','pinyin.yaml','punctuation.yaml','symbols.yaml']:
        (assets/name).write_bytes(package.read('assets/shared/'+name))
    for name in ['TSCharacters','TSCharactersExt','TSPhrases','CJK_Compatibility_Ideographs']:
        (assets/(name+'.txt')).write_bytes(package.read('assets/shared/opencc/'+name+'.txt'))
    config = package.read('assets/shared/opencc/t2s.json').decode()
    (assets/'t2s.json').write_text(config.replace('ocd2','text').replace('.text','.txt'),encoding='utf8')
words = sdk/'words'
with zipfile.ZipFile(bc) as package:
    (assets/'BC-LICENSE.md').write_bytes(package.read('META-INF/LICENSE.md'))
tables = ['base','8105','ext','finance']
for table in tables:
    shutil.copy(words/'data'/(table+'.dict.yaml'),assets)
for license_file in ['CC-BY-SA-4.0.txt','Unicode-3.0.txt','GPL-3.0.txt']:
    shutil.copy(words/'LICENSES'/license_file,assets)
shutil.copy(words/'THIRD_PARTY_NOTICES.md',assets)
shutil.copy('NOTICE.md',assets)
shutil.copy('english.txt',assets)
dictionary = assets/'luna_pinyin.dict.yaml'
dictionary.write_text(dictionary.read_text(encoding='utf8').replace('use_preset_vocabulary: true',
    'use_preset_vocabulary: true\nimport_tables: [base, "8105", ext, finance]'),encoding='utf8')
(assets/'default.custom.yaml').write_text('patch:\n  schema_list: [{schema: luna_pinyin_simp}]\n  menu/page_size: 9\n')
(assets/'luna_pinyin_simp.custom.yaml').write_text('patch:\n  translator/enable_user_dict: false\n')
schemes.generate(sdk,assets)
(out/'stdio.h').touch()
(out/'jni_md.h').write_text('#define JNIEXPORT __attribute__((visibility("default")))\n#define JNIIMPORT\n#define JNICALL\ntypedef int jint; typedef signed char jbyte; typedef long long jlong;\n')
run(sdk/'compiler/ziglang/zig.exe','cc','-target','aarch64-linux-android','-shared','-nostdlib','-ffreestanding','-fPIC','-Os','-s','-Wl,-z,max-page-size=16384','-Ibuild','-I',jdk/'include','-I',sdk,'bridge.c','-L',libs,'-lrime_jni','-o',libs/'libime.so')
run(tools/'aapt.exe','package','-f','-M','AndroidManifest.xml','-S','res','-A',assets,'-I',jar,'-F',out/'app.apk')
run('javac','-encoding','UTF-8','--release','8','-cp',str(jar)+os.pathsep+str(bc),'-d',out/'classes',*Path('.').glob('*.java'))
run('java','-cp',tools/'lib/d8.jar','com.android.tools.r8.R8','--lib',jar,'--min-api','28','--output',out,'--pg-conf','keep.pro',bc,*list((out/'classes').rglob('*.class')))
with zipfile.ZipFile(out/'app.apk','a',zipfile.ZIP_DEFLATED) as apk:
    for file in [out/'classes.dex',*libs.glob('*.so')]:
        apk.write(file,file.relative_to(out))
run(tools/'zipalign.exe','-f','4',out/'app.apk',out/'aligned.apk')
run(tools/'apksigner.bat','sign','--ks',os.environ['MJ_KEYSTORE'],'--ks-pass','env:MJ_PASSWORD','--out','MiJian-Mobile-1.0.10.apk',out/'aligned.apk')
