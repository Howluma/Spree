from pathlib import Path
import zipfile,json,hashlib,os,re
from PIL import Image
root=Path('/mnt/data')
# Build a new binary from the exact user-provided original, preserving existing features.
base=root/'SpreeCore-2.0.8.jar'; dst=root/'SpreeCore-2.1.1.jar'
patched=root/'spree211/patched/dev/howluma/spreecore'
mods=root/'spree-expansion/modified'
classes=root/'spree211/classes/dev/howluma/spreecore/expansion'
updates={}
for name in ['SpreeCorePlugin','CombatManager','TalentEffects']:
    updates[f'dev/howluma/spreecore/{name}.class']=(mods/f'{name}.class').read_bytes()
for name in ['LegendaryType','LegendaryManager','LegendaryLore1841','FinalLegendaries1868']:
    updates[f'dev/howluma/spreecore/{name}.class']=(patched/f'{name}.class').read_bytes()
updates['dev/howluma/spreecore/rules/RulesListener.class']=(patched/'rules/RulesListener.class').read_bytes()
# Do NOT include the browser layout patch: the native 27-slot browser already displays all 12
# from LegendaryType.values at slots 10-21 with matching slot->index click handling.
for p in classes.glob('*.class'):
    updates[f'dev/howluma/spreecore/expansion/{p.name}']=p.read_bytes()
with zipfile.ZipFile(base) as zin, zipfile.ZipFile(dst,'w') as zout:
    existing=set()
    for info in zin.infolist():
        existing.add(info.filename)
        data=updates.get(info.filename)
        if data is None: data=zin.read(info.filename)
        if info.filename=='plugin.yml':
            assert b'version: 2.0.8-legendary-v5' in data
            data=data.replace(b'version: 2.0.8-legendary-v5',b'version: 2.1.1')
        zout.writestr(info,data)
    for name,content in updates.items():
        if name not in existing: zout.writestr(name,content)
with zipfile.ZipFile(dst) as zin:
    assert zin.testzip() is None
    assert b'version: 2.1.1\n' in zin.read('plugin.yml')
    assert len(zin.namelist())==len(set(zin.namelist()))
    for name in updates: assert name in zin.namelist()
    assert zin.read('dev/howluma/spreecore/MenuManager.class')==zipfile.ZipFile(base).read('dev/howluma/spreecore/MenuManager.class')
print('JAR built:',dst.name, 'size',dst.stat().st_size,'class replacements',len(updates),'sha256',hashlib.sha256(dst.read_bytes()).hexdigest())

packdir=root/'Spree-SMP-1.11-build'; out=root/'Spree-SMP-1.12.zip'
metadata=packdir/'pack.mcmeta'
mc=json.loads(metadata.read_text(encoding='utf-8'))
mc['pack']['description']='Spree SMP 1.12'
metadata.write_text(json.dumps(mc,indent=2,ensure_ascii=False)+'\n',encoding='utf-8')
jsons=list(packdir.rglob('*.json'))
for p in jsons:
    json.loads(p.read_text(encoding='utf-8'))
fx=list((packdir/'assets/howluma/textures/item').glob('fx_*.png'))
for p in fx:
    with Image.open(p) as im:
        assert im.size==(16,16), (p.name,im.size)
models=list((packdir/'assets/howluma/models/item').glob('fx_*.json'))
items=list((packdir/'assets/howluma/items').glob('fx_*.json'))
assert len(fx)==len(items)==len(models)==21,(len(fx),len(items),len(models))
for item in items:
    assert (packdir/'assets/howluma/models/item'/item.name).exists(),item.name
for model in models:
    assert (packdir/'assets/howluma/textures/item'/f'{model.stem}.png').exists(),model.name
sounds=json.loads((packdir/'assets/howluma/sounds.json').read_text())
required=['deadpoint','deadpoint_dash','faultline','parallax','crescendo','flicker','tundra','butcherer','stormbreaker','aquifer','darkheart','hailstorm','bloodsbane']
for nm in required:
    key=f'ability.{nm}';assert key in sounds,key
    assert (packdir/f'assets/howluma/sounds/ability/{nm}.ogg').exists(),key
# Ensure that all referenced model parents and textures in the items actually exist.
for p in packdir.rglob('*.json'):
    if 'assets' not in p.parts:continue
    data=json.loads(p.read_text(encoding='utf8'))
    if not isinstance(data,dict):continue
    if p.parent.name!='items':continue
    if 'assets/howluma' not in str(p):continue
    m=data.get('model',{})
    if isinstance(m,dict) and m.get('type')=='minecraft:model':
        model=m.get('model')
        if isinstance(model,str) and model.startswith('howluma:'):
            modname=model.split(':')[1]
            assert (packdir/'assets/howluma/models'/f'{modname}.json').exists(),(p,model)
with zipfile.ZipFile(out,'w',zipfile.ZIP_DEFLATED,compresslevel=6) as z:
    for p in sorted(packdir.rglob('*')):
        if p.is_file():z.write(p,p.relative_to(packdir).as_posix())
with zipfile.ZipFile(out) as z:
    assert z.testzip() is None
    assert len(z.namelist())==len(set(z.namelist()))
print('Resource pack:',out.name,'size',out.stat().st_size, 'JSON',len(jsons),'FX 16x16',len(fx),'custom sound events',len(required),'sha256',hashlib.sha256(out.read_bytes()).hexdigest())