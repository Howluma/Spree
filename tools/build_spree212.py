#!/usr/bin/env python3
"""Rebuild SpreeCore-2.1.2.jar from user-provided 2.1.1 and source patches.

The original 2.0.8 binary plus 2.1.1 delta is preserved. This only replaces
legendary lore producer methods, migrator class, and expansion hooks.
"""
from pathlib import Path
import subprocess,zipfile,hashlib,re,sys
ROOT=Path('/mnt/data')
WORK=ROOT/'lore212'
BASE=ROOT/'SpreeCore-2.1.1.jar'
DST=ROOT/'SpreeCore-2.1.2.jar'
CLASSES=WORK/'classes'
SRC=WORK/'src/dev/howluma/spreecore/expansion'
PATCH=WORK/'patched/dev/howluma/spreecore'
def run(*args):subprocess.run(args,check=True,stdout=subprocess.PIPE,stderr=subprocess.PIPE)
run('javac','-encoding','UTF-8','-d',str(CLASSES),str(SRC/'UnifiedLegendaryLore.java'),str(SRC/'LegendaryExpansion.java'))
run('javac','--add-exports','java.base/jdk.internal.org.objectweb.asm=ALL-UNNAMED','-d',str(CLASSES),str(WORK/'SpreeLorePatch212.java'))
with zipfile.ZipFile(BASE) as zin:
    replacements={}
    for cls in ('LegendaryManager','LegendaryLore1841','FinalLegendaries1868'):
        path=f'dev/howluma/spreecore/{cls}.class'
        original=WORK/'original'/f'{cls}.class'
        original.parent.mkdir(parents=True,exist_ok=True)
        original.write_bytes(zin.read(path))
        target=PATCH/f'{cls}.class'
        target.parent.mkdir(parents=True,exist_ok=True)
        run('java','--add-exports','java.base/jdk.internal.org.objectweb.asm=ALL-UNNAMED','-cp',str(CLASSES),'SpreeLorePatch212',str(original),str(target))
        replacements[path]=target.read_bytes()
    for cl in (CLASSES/'dev/howluma/spreecore/expansion').glob('*.class'):
        replacements['dev/howluma/spreecore/expansion/'+cl.name]=cl.read_bytes()
    old=set()
    with zipfile.ZipFile(DST,'w') as out:
        for info in zin.infolist():
            old.add(info.filename)
            content=replacements.get(info.filename)
            if content is None:content=zin.read(info.filename)
            if info.filename=='plugin.yml':
                if b'version: 2.1.1' not in content:raise RuntimeError('Unexpected source jar version')
                content=content.replace(b'version: 2.1.1',b'version: 2.1.2')
            out.writestr(info,content)
        for name,content in replacements.items():
            if name not in old:out.writestr(name,content)
with zipfile.ZipFile(BASE) as original, zipfile.ZipFile(DST) as new:
    assert new.testzip() is None
    names=new.namelist()
    assert len(names)==len(set(names))
    assert b'version: 2.1.2' in new.read('plugin.yml')
    for path,expected in replacements.items():assert new.read(path)==expected
    for path in original.namelist():
        if path not in replacements and path!='plugin.yml':
            assert new.read(path)==original.read(path),path
    assert b'UnifiedLegendaryLore' in new.read('dev/howluma/spreecore/LegendaryManager.class')
    assert b'UnifiedLegendaryLore' in new.read('dev/howluma/spreecore/LegendaryLore1841.class')
    assert b'UnifiedLegendaryLore' in new.read('dev/howluma/spreecore/FinalLegendaries1868.class')
print('BUILT',DST.name,'size',DST.stat().st_size,'SHA256',hashlib.sha256(DST.read_bytes()).hexdigest(),'files overridden',len(replacements))