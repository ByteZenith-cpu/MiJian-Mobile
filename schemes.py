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

def build_shortcuts(assets):
    conversion = {}
    for line in (assets/'TSCharacters.txt').read_text(encoding='utf8').splitlines():
        if not line.startswith('#') and '\t' in line:
            key,values = line.split('\t',1)
            if len(key)==1 and values.strip():
                conversion[ord(key)] = values.split()[0]
    words = {}
    readings = {}
    for table in ['8105','base','ext','finance']:
        for line in (assets/(table+'.dict.yaml')).read_text(encoding='utf8').splitlines():
            fields = line.split('\t')
            if len(fields)<2 or line.startswith('#'):
                continue
            word,code = fields[:2]
            if len(word)==1:
                readings.setdefault(word,code)
            elif len(code.split())==len(word):
                words[word,code] = int(fields[2]) if len(fields)>2 and fields[2].isdigit() else 1
    public_words = set(words)
    known = {word for word,code in words}
    frequency = {}
    for line in (assets/'essay.txt').read_text(encoding='utf8').splitlines():
        fields=line.split()
        if len(fields)!=2 or not fields[1].isdigit():
            continue
        word = fields[0].translate(conversion)
        frequency[word] = max(frequency.get(word,0),int(fields[1]))
        if int(fields[1])>=50 and len(word)>1 and word not in known and all(c in readings for c in word):
            words[word,' '.join(readings[c] for c in word)] = 1
    ranking = sorted(words,key=lambda item:frequency.get(item[0],words[item]),reverse=True)
    # Keep exact common readings separate from ambiguous abbreviations.
    exact, following = {}, {}
    for line in (assets/'8105.dict.yaml').read_text(encoding='utf8').splitlines():
        row = line.split('\t')
        if len(row)==3 and row[2].isdigit() and len(row[0])==1:
            char = row[0].translate(conversion)
            score = min(int(row[2])*30, frequency.get(char,0))
            if score>=5000:
                exact.setdefault(row[1],{})[char] = score
    partial = {}
    for word,code in ranking:
        if frequency.get(word,0)>=1000:
            spelling=code.replace(' ','')
            exact.setdefault(spelling,{})[word] = frequency[word]
            if frequency[word]>=5000 and len(code.split()[-1])>=3 and len(spelling)>=5:
                partial.setdefault(spelling[:-1],word)
    for word,code in sorted(public_words,key=lambda k:(-words[k],k)):
        if len(word)==2:
            following.setdefault(word[0],{})[word[1]]=words[word,code]
    with (assets/'suggest.tsv').open('w',encoding='utf8') as out:
        for key,word in partial.items():
            if key not in exact:
                print('~'+key,word,sep='\t',file=out)
        for prefix,table in [('=',exact),('+',following)]:
            for key,values in table.items():
                top = sorted(values,key=values.get,reverse=True)
                preferred = {'=ni':'你呢尼','=hao':'好号','+你':'好们的是在有要也','+好':'的啊吗','+我':'们的想','+们':'的都在','+的':'人话事'}.get(prefix+key,'')
                items = list(dict.fromkeys([*preferred,*top]))[:8 if prefix=='+' else 3]
                print(prefix+key,*items,sep='\t',file=out)
    with (assets/'mixed.tsv').open('w',encoding='utf8',newline='\n') as output:
        for word,code in ranking:
            output.write(word+'\t'+code+'\n')

def generate(sdk, assets):
    build_shortcuts(assets)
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
