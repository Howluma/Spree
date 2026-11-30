from pathlib import Path
from zipfile import ZipFile,ZIP_DEFLATED
import hashlib,subprocess
root=Path('/mnt/data/spree218');base=Path('/mnt/data/SpreeCore-2.1.7.jar');out=Path('/mnt/data/SpreeCore-2.1.8.jar')
sources=sorted((root/'src/dev/howluma/spreecore/expansion').glob('*.java'))
subprocess.run(['javac','-encoding','UTF-8','-d',str(root/'classes'),*map(str,sources)],check=True)
subprocess.run(['javac','--add-exports=java.base/jdk.internal.org.objectweb.asm=ALL-UNNAMED',
 '-d',str(root),str(root/'Spree218Patch.java')],check=True)
changes={str(p.relative_to(root/'classes')):p.read_bytes() for p in (root/'classes/dev/howluma/spreecore/expansion').rglob('*.class')}
for cls in ('FinalLegendaries1868','LegendaryManager','LegendaryDropGlow1845','LegendaryNamePalette'):
 name='dev/howluma/spreecore/'+cls+'.class'
 with ZipFile(base) as z: data=z.read(name)
 source=root/(cls+'.orig.class');dest=root/(cls+'.patched.class')
 source.write_bytes(data)
 subprocess.run(['java','--add-exports=java.base/jdk.internal.org.objectweb.asm=ALL-UNNAMED',
  '-cp',str(root),'Spree218Patch',str(source),str(dest),cls],check=True)
 changes[name]=dest.read_bytes()
with ZipFile(base) as old, ZipFile(out,'w',compression=ZIP_DEFLATED,compresslevel=7) as zip_out:
 installed=set()
 for info in old.infolist():
  installed.add(info.filename)
  data=changes.get(info.filename,old.read(info.filename))
  if info.filename=='plugin.yml':
   assert b'version: 2.1.7' in data
   data=data.replace(b'version: 2.1.7',b'version: 2.1.8')
  zip_out.writestr(info,data)
 for name,data in changes.items():
  if name not in installed:zip_out.writestr(name,data)
with ZipFile(base) as old, ZipFile(out) as new:
 assert new.testzip() is None
 assert len(new.namelist())==len(set(new.namelist()))
 assert b'version: 2.1.8' in new.read('plugin.yml')
 for name in old.namelist():
  if name not in changes and name!='plugin.yml':assert old.read(name)==new.read(name),name
 for klass in ('LegendaryExpansion','AbilityModelRenderer','LegendaryVisualParity','DarkheartEffects'):
  assert 'dev/howluma/spreecore/expansion/'+klass+'.class' in new.namelist()
print('BUILT',out,'bytes',out.stat().st_size,'classes',len(changes),'sha256',hashlib.sha256(out.read_bytes()).hexdigest())
