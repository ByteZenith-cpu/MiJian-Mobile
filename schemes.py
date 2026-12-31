"""Create self-contained Rime profiles and contact spelling tables."""
import re

LAYOUTS = ['luna_pinyin','double_pinyin','double_pinyin_flypy','double_pinyin_mspy',
           'double_pinyin_abc','double_pinyin_pyjj','double_pinyin_st']

def encode(syllable, rules):
    for rule in rules:
        if not rule.startswith(('xform/', 'xlit/')):
            continue
        op, pattern, replacement, _ = rule.split('/',3)
        if op == 'xlit':
            syllable = syllable.translate(str.maketrans(pattern,replacement))
        else:
            syllable = re.sub(pattern,replacement.replace('$',chr(92)),syllable)
    return syllable

def generate(sdk, assets):
    names = {}
    for line in (assets/'8105.dict.yaml').read_text(encoding='utf8').splitlines():
        if '\t' in line:
            char, spelling, *_ = line.split('\t')
            names.setdefault(char,spelling)
    (assets/'names.txt').write_text(''.join(k+v+'\n' for k,v in names.items()),encoding='utf8')
    pinyin = (assets/'pinyin.yaml').read_text(encoding='utf8')
    def group(name):
        block = pinyin.split('\n'+name+':',1)[1].split('\n\n',1)[0]
        return [s.strip()[2:].split('#')[0].strip() for s in block.splitlines() if s.strip().startswith('- ')]
    fuzzy = group('zh_z_bufen')+group('n_l_bufen')+group('en_eng_bufen')
    for index,layout in enumerate(LAYOUTS):
        path = assets if not index else sdk/'double'
        source = (path/(layout+'.schema.yaml')).read_text(encoding='utf8')
        source = re.sub(r'  dependencies:\n    - stroke\n|    - reverse_lookup_translator\n','',source)
        before,rest = re.split(r'  algebra:[^\n]*\n',source,maxsplit=1)
        algebra,after = rest.split('\ntranslator:',1)
        rules = [s.strip()[2:] for s in algebra.splitlines() if s.strip().startswith('- ')]
        if not index:
            rules = group('abbreviation')
        mapping = [s+' '+encode(s,rules) for s in sorted(set(names.values()))]
        (assets/f'codes{index}.txt').write_text('\n'.join(mapping),encoding='utf8')
        for flags in range(4):
            key = f'mj{index}{flags}'
            active = (fuzzy if flags & 1 else []) + rules
            if flags & 2 and not index:
                active += group('spelling_correction') + group('key_correction')
            tail = re.sub(r'  prism: .*\n','',after)
            config = before.replace('schema_id: '+layout,'schema_id: '+key)
            config += '  algebra:\n'+''.join('    - '+rule+'\n' for rule in active)
            config += '\ntranslator:\n  prism: '+key+'\n  enable_user_dict: false\n  enable_completion: '+('true' if flags & 2 else 'false')+tail
            (assets/(key+'.schema.yaml')).write_text(config,encoding='utf8')
