from pathlib import Path
from zipfile import ZipFile,ZIP_DEFLATED
import subprocess,hashlib
root=Path('/mnt/data/spree217');base=Path('/mnt/data/SpreeCore-2.1.6.jar');out=Path('/mnt/data/SpreeCore-2.1.7.jar')
sources=list((root/'src/dev/howluma/spreecore/expansion').glob('*.java'))
subprocess.run(['javac','-encoding','UTF-8','-d',str(root/'classes'),*map(str,sources)],check=True)
subprocess.run(['javac','--add-exports=java.base/jdk.internal.org.objectweb.asm=ALL-UNNAMED',
  '-d',str(root),str(root/'Spree217Patch.java')],check=True)
changes={'dev/howluma/spreecore/expansion/'+p.name:p.read_bytes() for p in (root/'classes/dev/howluma/spreecore/expansion').glob('*.class')}
for internal,name in (
 ('dev/howluma/spreecore/rules/InventoryController.class','InventoryController'),
 ('dev/howluma/spreecore/rules/RulesListener.class','RulesListener'),
 ('dev/howluma/spreecore/SpreeUi20.class','SpreeUi20'),
 ('dev/howluma/spreecore/FinalLegendaries1868.class','FinalLegendaries1868')):
 with ZipFile(base) as z:data=z.read(internal)
 inp=root/(name+'.orig.class');inp.write_bytes(data)
 dst=root/(name+'.patched.class')
 subprocess.run(['java','--add-exports=java.base/jdk.internal.org.objectweb.asm=ALL-UNNAMED',
    '-cp',str(root),'Spree217Patch',str(inp),str(dst),name],check=True)
 changes[internal]=dst.read_bytes()
with ZipFile(base) as z,ZipFile(out,'w',compression=ZIP_DEFLATED,compresslevel=6) as dest:
 original=set()
 for info in z.infolist():
  original.add(info.filename)
  data=changes.get(info.filename,z.read(info.filename))
  if info.filename=='plugin.yml':
   assert b'version: 2.1.6' in data
   data=data.replace(b'version: 2.1.6',b'version: 2.1.7')
  dest.writestr(info,data)
 for name,data in changes.items():
  if name not in original:dest.writestr(name,data)
with ZipFile(base) as old,ZipFile(out) as new:
 assert new.testzip() is None
 assert len(new.namelist())==len(set(new.namelist()))
 assert b'version: 2.1.7' in new.read('plugin.yml')
 for name in old.namelist():
  if name not in changes and name!='plugin.yml':assert old.read(name)==new.read(name),name
 for name in ('HailstormVisuals','CreativeInventoryFix','SpreeGlowPalette'):
  assert f'dev/howluma/spreecore/expansion/{name}.class' in new.namelist()
print('BUILT',out,'bytes',out.stat().st_size,'changed classes',len(changes),'sha256',hashlib.sha256(out.read_bytes()).hexdigest())
