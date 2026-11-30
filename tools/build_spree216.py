#!/usr/bin/env python3
"""Rebuild SpreeCore 2.1.6 from supplied deployed SpreeCore 2.1.5 JAR.

Native source on GitHub main predates the user's deployed 2.0.8 binary.
This overlay is a *draft* reproducible compatibility build, not a clean
source rebuild. It never overwrites the earlier JAR.
"""
from pathlib import Path
import subprocess, zipfile, hashlib

root=Path(__file__).resolve().parents[1]
src=root/'src/main/java/dev/howluma/spreecore/expansion'
input_jar=root/'SpreeCore-2.1.5.jar'
output_jar=root/'SpreeCore-2.1.6.jar'
classes=root/'build/spree216/classes'
classes.mkdir(parents=True,exist_ok=True)
java=sorted(str(p) for p in src.glob('*.java'))
assert input_jar.is_file(), 'Place deployed SpreeCore-2.1.5.jar at repository root'
subprocess.run(['javac','-encoding','UTF-8','-d',str(classes),*java],check=True)
tool=root/'tools/SpreeMenuModelPatch216.java'
subprocess.run(['javac','--add-exports=java.base/jdk.internal.org.objectweb.asm=ALL-UNNAMED','-d',str(root/'build/spree216'),str(tool)],check=True)
patches={'dev/howluma/spreecore/expansion/'+p.name:p.read_bytes() for p in (classes/'dev/howluma/spreecore/expansion').glob('*.class')}
with zipfile.ZipFile(input_jar) as old:
  path='dev/howluma/spreecore/SpreeVisualBridge.class'
  original=root/'build/spree216/SpreeVisualBridge215.class'
  patched=root/'build/spree216/SpreeVisualBridge216.class'
  original.write_bytes(old.read(path))
  subprocess.run(['java','--add-exports=java.base/jdk.internal.org.objectweb.asm=ALL-UNNAMED',
    '-cp',str(root/'build/spree216'),'SpreeMenuModelPatch216',str(original),str(patched)],check=True)
  patches[path]=patched.read_bytes()
  with zipfile.ZipFile(output_jar,'w',compression=zipfile.ZIP_DEFLATED) as new:
    seen=set()
    for item in old.infolist():
      name=item.filename;seen.add(name);data=patches.get(name,old.read(name))
      if name=='plugin.yml':
        assert b'version: 2.1.5' in data
        data=data.replace(b'version: 2.1.5',b'version: 2.1.6')
      new.writestr(item,data)
    for name,data in patches.items():
      if name not in seen:new.writestr(name,data)
with zipfile.ZipFile(output_jar) as check:
  assert check.testzip() is None
  assert len(check.namelist())==len(set(check.namelist()))
  assert b'version: 2.1.6' in check.read('plugin.yml')
print(output_jar.name,hashlib.sha256(output_jar.read_bytes()).hexdigest())
