#!/usr/bin/env python3
"""Rebuild SpreeCore 2.1.3 from the previously delivered 2.1.2 JAR.

Only the 3 expansion classes and their compiler-generated nested classes change.
The native SpreeCore classes and older lore ASM injection remain unchanged.
"""
import zipfile,hashlib,subprocess
from pathlib import Path
BASE=Path('/mnt/data/SpreeCore-2.1.2.jar')
DST=Path('/mnt/data/SpreeCore-2.1.3.jar')
WORK=Path('/mnt/data/spree213')
CLASSES=WORK/'classes'
CLASSES.mkdir(parents=True,exist_ok=True)
sources=sorted((WORK/'src/dev/howluma/spreecore/expansion').glob('*.java'))
subprocess.run(['javac','-encoding','UTF-8','-d',str(CLASSES),*map(str,sources)],check=True)
replacements={}
for cl in (CLASSES/'dev/howluma/spreecore/expansion').glob('*.class'):
    replacements['dev/howluma/spreecore/expansion/'+cl.name]=cl.read_bytes()
with zipfile.ZipFile(BASE) as old,zipfile.ZipFile(DST,'w',compression=zipfile.ZIP_DEFLATED,compresslevel=7) as out:
    existing=set()
    for info in old.infolist():
        existing.add(info.filename)
        body=replacements.get(info.filename,old.read(info.filename))
        if info.filename=='plugin.yml':
            if b'version: 2.1.2' not in body:raise RuntimeError('Unexpected base JAR version')
            body=body.replace(b'version: 2.1.2',b'version: 2.1.3')
        out.writestr(info,body)
    for name,data in replacements.items():
        if name not in existing:out.writestr(name,data)
with zipfile.ZipFile(BASE) as old,zipfile.ZipFile(DST) as new:
    assert new.testzip() is None
    assert len(new.namelist())==len(set(new.namelist()))
    assert new.read('plugin.yml').count(b'version: 2.1.3')==1
    for name,data in replacements.items(): assert new.read(name)==data
    for path in old.namelist():
        if path!='plugin.yml' and path not in replacements:
            assert old.read(path)==new.read(path), f'Unintended modification: {path}'
    assert b'UnifiedLegendaryLore' in new.read('dev/howluma/spreecore/LegendaryManager.class')
    assert b'UnifiedLegendaryLore' in new.read('dev/howluma/spreecore/LegendaryLore1841.class')
    assert b'UnifiedLegendaryLore' in new.read('dev/howluma/spreecore/FinalLegendaries1868.class')
    assert b'LegendaryStorageGuard' in new.read('dev/howluma/spreecore/expansion/LegendaryExpansion.class')
    assert b'SHARPNESS' in new.read('dev/howluma/spreecore/expansion/LegendaryExpansion.class')
print('BUILD',DST.name,'bytes',DST.stat().st_size,'sha256',hashlib.sha256(DST.read_bytes()).hexdigest(),
      'compiled expansion classes',len(replacements))