from pathlib import Path
from zipfile import ZipFile,ZIP_DEFLATED
from PIL import Image
import json,io,colorsys,hashlib
ROOT=Path('/mnt/data');OLD=ROOT/'Spree-SMP-1.16.zip';OUT=ROOT/'Spree-SMP-1.17.zip'
with ZipFile(OLD) as z: W={name:z.read(name) for name in z.namelist() if not name.endswith('/')}

# Return Hailstorm's original dark gunmetal + steel/wood atlas. Preserve
# its PixelLab model UVs; ONLY recolor a few blue-lit internal segments.
original=Image.open(ROOT/'plasma_rifle.png').convert('RGBA'); image=original.copy()
changed=0
for y in range(image.height):
  for x in range(image.width):
    r,g,b,a=original.getpixel((x,y))
    if a<10:continue
    # The core and thin illuminated bands are at the center of the source atlas.
    # Restore all exterior gunmetal/ornaments; shift ONLY cyan-blue glass panels.
    h,s,v=colorsys.rgb_to_hsv(r/255,g/255,b/255)
    if 19<=x<=39 and 12<=y<=42 and .43<=s and .44<=v and .44<=h<=.57:
       nh=.585 # icy blue (211 degrees), no mint green
       nr,ng,nb=colorsys.hsv_to_rgb(nh,min(.9,s*1.08),min(1.,v*1.04))
       image.putpixel((x,y),(int(nr*255),int(ng*255),int(nb*255),a));changed+=1
b=io.BytesIO();image.save(b,format='PNG');W['assets/howluma/textures/item/hailstorm.png']=b.getvalue()

# 16x16 hand-drawn pixel texture tiles for 3D crystalline hailstone.
tex=Image.new('RGBA',(16,16),(0,0,0,0));pix=tex.load()
tiles=[
  [(10,40,92),(19,74,140),(48,136,216),(98,205,252)],
  [(6,30,75),(21,63,128),(57,144,225),(190,237,255)],
  [(15,50,113),(29,99,168),(93,186,250),(230,253,255)],
  [(8,40,105),(36,94,179),(86,175,241),(148,224,255)],
]
for ty in range(4):
 for tx in range(4):
  palette=tiles[ty]
  for yy in range(4):
   for xx in range(4):
    j=(tx+yy//2+xx//2)%4
    c=palette[j]
    pix[tx*4+xx,ty*4+yy]=(*c,255)
tex.save(ROOT/'spree217'/'hailstorm_iceball.png')
b=io.BytesIO();tex.save(b,format='PNG');W['assets/howluma/textures/item/fx_hailstorm_bullet.png']=b.getvalue()
W['assets/howluma/textures/item/fx_hailstorm_railshot.png']=b.getvalue()

def cube(a,b,tile):
  ux=(tile%4)*4;uy=(tile//4)*4
  face={"uv":[ux,uy,ux+4,uy+4],"texture":"#0"}
  return {'from':a,'to':b,'faces':{f:face.copy() for f in ['north','south','east','west','up','down']}}
# Actual 3D voxel sphere with stepped layers: central faceted shell, crystal spikes.
parts=[
 cube([5,5,5],[11,11,11],1),
 cube([4,6,6],[12,10,10],2),cube([6,4,6],[10,12,10],2),cube([6,6,4],[10,10,12],2),
 cube([3,7,7],[13,9,9],3),cube([7,3,7],[9,13,9],3),cube([7,7,3],[9,9,13],3),
 cube([5,5,7],[7,7,9],4),cube([9,9,7],[11,11,9],4),
 cube([7,5,5],[9,7,7],5),cube([7,9,9],[9,11,11],5),
 cube([5,7,5],[7,9,7],6),cube([9,7,9],[11,9,11],6),
 cube([6,6,6],[10,10,10],7),
 cube([5,8,6],[6,9,8],9),cube([10,7,8],[11,9,10],9),
 cube([8,10,6],[9,11,9],10),cube([7,5,9],[10,6,10],10),
]
for model,texture in [('fx_hailstorm_bullet','fx_hailstorm_bullet'),('fx_hailstorm_railshot','fx_hailstorm_railshot')]:
  spec={'credit':'Spree SMP | 16x16 voxel ice projectile','texture_size':[16,16],
        'textures':{'0':f'howluma:item/{texture}','particle':f'howluma:item/{texture}'},
        'elements':parts,
        'display':{'fixed':{'scale':[.65,.65,.65]},'gui':{'rotation':[25,45,0]},'thirdperson_righthand':{'scale':[.7,.7,.7]}}}
  W[f'assets/howluma/models/item/{model}.json']=json.dumps(spec,indent=2).encode()
  W[f'assets/howluma/items/{model}.json']=json.dumps({'model':{'type':'minecraft:model','model':f'howluma:item/{model}'}},indent=2).encode()

# Bow: fully specified idle + draw states in both modern item_model and
# Custom Model Data fallback. Avoid a vanilla bow silhouette on partial draws.
parallax={'type':'minecraft:condition','property':'minecraft:using_item',
 'on_false':{'type':'minecraft:model','model':'howluma:item/parallax'},
 'on_true':{'type':'minecraft:range_dispatch','property':'minecraft:use_duration','scale':0.05,
     'entries':[{'threshold':0.,'model':{'type':'minecraft:model','model':'howluma:item/parallax_1'}},
                {'threshold':.65,'model':{'type':'minecraft:model','model':'howluma:item/parallax_2'}}],
     'fallback':{'type':'minecraft:model','model':'howluma:item/parallax_1'}}}
W['assets/howluma/items/parallax.json']=json.dumps({'model':parallax},indent=2).encode()
# Existing vanilla fallback preserved; exact 721010 priority, transparent
# to older weapons and ordinary bows with other Custom Model Data values.
vanilla={'type':'minecraft:condition','property':'minecraft:using_item',
 'on_false':{'type':'minecraft:model','model':'minecraft:item/bow'},
 'on_true':{'type':'minecraft:range_dispatch','property':'minecraft:use_duration','scale':0.05,
  'entries':[{'threshold':0,'model':{'type':'minecraft:model','model':'minecraft:item/bow_pulling_0'}},
             {'threshold':.65,'model':{'type':'minecraft:model','model':'minecraft:item/bow_pulling_1'}},
             {'threshold':.9,'model':{'type':'minecraft:model','model':'minecraft:item/bow_pulling_2'}}],
  'fallback':{'type':'minecraft:model','model':'minecraft:item/bow_pulling_0'}}}
W['assets/minecraft/items/bow.json']=json.dumps({'model':{
 'type':'minecraft:range_dispatch','property':'minecraft:custom_model_data','index':0,
 'entries':[{'threshold':721010,'model':parallax},{'threshold':721011,'model':vanilla}],
 'fallback':vanilla}},indent=2).encode()
meta=json.loads(W['pack.mcmeta']);meta['pack']['description']='Spree SMP 1.17';W['pack.mcmeta']=json.dumps(meta,indent=2).encode()

# Model linter: verifies asset IDs resolve to JSON models with real elements,
# each #texture exists, and no 2D sprites accidentally count as 3D models.
fx=[name for name in W if name.startswith('assets/howluma/items/fx_') and name.endswith('.json')]
for path in fx:
 d=json.loads(W[path]);value=d['model']['model'];assert value.startswith('howluma:item/'),(path,value)
 name=value.rsplit('/',1)[-1];m=f'assets/howluma/models/item/{name}.json'
 assert m in W,(path,m)
 spec=json.loads(W[m]);assert len(spec.get('elements',[]))>=1,(m,'no 3D geometry')
 for src in spec.get('textures',{}).values():
  if isinstance(src,str) and not src.startswith('#'):
   ns,texture=src.split(':',1);assert f'assets/{ns}/textures/{texture}.png' in W,(m,src)
for model in ('parallax','parallax_1','parallax_2'):
 assert f'assets/howluma/models/item/{model}.json' in W
 for src in json.loads(W[f'assets/howluma/models/item/{model}.json'])['textures'].values():
  ns,texpath=src.split(':',1);assert f'assets/{ns}/textures/{texpath}.png' in W
with ZipFile(OUT,'w',compression=ZIP_DEFLATED,compresslevel=6) as z:
  for path,raw in sorted(W.items()):z.writestr(path,raw)
with ZipFile(OUT) as z:
 assert z.testzip() is None
 for name in z.namelist():
  if name.endswith('.json'):json.loads(z.read(name))
print('Built',OUT.name,'size',OUT.stat().st_size,'effect_models',len(fx),'icebox_elements',len(parts),'palette_pixels',changed,'sha256',hashlib.sha256(OUT.read_bytes()).hexdigest())
