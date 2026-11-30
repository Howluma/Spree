from zipfile import ZipFile,ZIP_DEFLATED
from pathlib import Path
from PIL import Image
from io import BytesIO
import json,colorsys,re
out=Path('/mnt/data/Spree-SMP-1.18.zip')
prior=ZipFile('/mnt/data/Spree-SMP-1.17.zip')
old=ZipFile('/mnt/data/Spree-SMP-1.12.zip')
pantheon=ZipFile('/mnt/data/Pantheon-RP-1.8.24.zip')
pack={name:prior.read(name) for name in prior.namelist() if not name.endswith('/')}

# Revert *every* custom voxel FX model to camera-facing pixel sprite meshes.
# Existing item definitions and texture names stay valid, preserving older uses.
reverted=[]
for name in list(pack):
 if re.match(r'assets/howluma/models/item/fx_[a-z0-9_]+\.json$',name):
  key=name.split('/')[-1][:-5]
  previous=old.read(name) if name in old.namelist() else None
  obj=json.loads(previous) if previous else {'parent':'minecraft:item/generated','textures':{'layer0':f'howluma:item/{key}'}}
  pack[name]=(json.dumps(obj,separators=(',',':'))+'\n').encode()
  texture='assets/howluma/textures/item/'+key+'.png'
  if texture in old.namelist():pack[texture]=old.read(texture)
  reverted.append(name)

# Deadpoint was erroneously based on Varatha (bident). The intended Pantheon
# weapon is Enyalios; its 64x64 texture atlas is ares_spear2.0.png.
model=json.loads(pantheon.read('assets/pantheon/models/item/enyalios.json'))
model['textures']={k:v.replace('pantheon:item/ares_spear2.0','howluma:item/deadpoint') for k,v in model['textures'].items()}
pack['assets/howluma/models/item/deadpoint.json']=(json.dumps(model,separators=(',',':'))+'\n').encode()

# Pixel-exact recolors: hue on painted pixels only; preserve alpha, atlas UVs
# and nearest-neighbor sharpness, no anti-aliasing or resizing.
def edit_png(image_bytes,fn):
 im=Image.open(BytesIO(image_bytes)).convert('RGBA')
 pix=im.load()
 for y in range(im.height):
  for x in range(im.width):
   rr,gg,bb,aa=pix[x,y]
   if aa==0:continue
   pix[x,y]=(*fn(rr,gg,bb),aa)
 output=BytesIO();im.save(output,format='PNG',optimize=True);return output.getvalue()

def blend(rgb,goal,t):return tuple(max(0,min(255,int(round(rgb[i]*(1-t)+goal[i]*t)))) for i in range(3))

def spear_color(r,g,b):
 h,s,v=colorsys.rgb_to_hsv(r/255,g/255,b/255)
 if s>.23 and (.02<h<.19): # ironwork brass and gilded details become scarlet
  lum=max(.2,v)
  return blend((r,g,b),(int(225*lum),int(67*lum),int(77*lum)),.80)
 if s>.20 and (h>=.92 or h<=.02):
  return blend((r,g,b),(210,56,68),.22)
 if .04<v<.85 and s<.2: # keep the steel and sharpen contrast
  return blend((r,g,b),(int(134*v),int(145*v),int(153*v)),.25)
 return (r,g,b)
pack['assets/howluma/textures/item/deadpoint.png']=edit_png(pantheon.read('assets/pantheon/textures/item/ares_spear2.0.png'),spear_color)

def make_hue_shift(rgb,target_hue):
 r,g,b=rgb;h,s,v=colorsys.rgb_to_hsv(r/255,g/255,b/255)
 # Shift saturated non-black pixels, preserve dark metal and detail shading.
 if s<.11 or v<.12:return rgb
 s=min(.75,max(.26,s*.94))
 return tuple(int(round(q*255)) for q in colorsys.hsv_to_rgb(target_hue,s,v))

def faultline_color(r,g,b):
 h,s,v=colorsys.rgb_to_hsv(r/255,g/255,b/255)
 if s>.16 and .40<h<.74:return make_hue_shift((r,g,b),.064)
 return (r,g,b)

def crescendo_color(r,g,b):
 h,s,v=colorsys.rgb_to_hsv(r/255,g/255,b/255)
 if s>.17 and (h<.20 or h>.90):
  return make_hue_shift((r,g,b),.972)
 return (r,g,b)

for weapon,fn in [('faultline',faultline_color),('crescendo',crescendo_color)]:
 name=f'assets/howluma/textures/item/{weapon}.png'
 pack[name]=edit_png(pack[name],fn)

# Tooltip borders need the same palette as the weapon and unified lore.
# Remap the original visible hues, retaining animation cells and transparency.
frame_targets={'deadpoint':0.995,'faultline':0.078,'parallax':0.112,'crescendo':0.971,'flicker':0.39}
for weapon,hue in frame_targets.items():
 for suffix in ('frame','background'):
  name=f'assets/howluma/textures/gui/sprites/tooltip/{weapon}_{suffix}.png'
  if name not in pack:continue
  def frame_transform(r,g,b):
   h,s,v=colorsys.rgb_to_hsv(r/255,g/255,b/255)
   if s<.17 or v<.09:return (r,g,b)
   new_s=s*.70 if suffix=='background' else min(1,s*.85)
   return tuple(int(round(q*255)) for q in colorsys.hsv_to_rgb(hue,new_s,v))
  pack[name]=edit_png(pack[name],frame_transform)

# No unreferenced 3D FX: every fx_ model is generated from a flat texture.
for name,raw in pack.items():
 if re.match(r'assets/howluma/models/item/fx_[a-z0-9_]+\.json$',name):
  obj=json.loads(raw)
  assert not obj.get('elements'),name
  assert obj.get('parent')=='minecraft:item/generated',name
  tex='assets/'+obj['textures']['layer0'].replace(':','/textures/')+'.png'
  assert tex in pack,(name,tex)
# Ensure new spear references the correct 64x64 atlas and there are no old bident refs.
assert model['texture_size']==[64,64]
assert 'bident' not in json.dumps(model).lower()
for name,raw in pack.items():
 if name.endswith('.json') or name=='pack.mcmeta':
  json.loads(raw)
if 'pack.mcmeta' in pack:
 info=json.loads(pack['pack.mcmeta']);info.setdefault('pack',{})['description']='Spree SMP 1.18'
 pack['pack.mcmeta']=(json.dumps(info,indent=2)+'\n').encode()
with ZipFile(out,'w',compression=ZIP_DEFLATED,compresslevel=7) as z:
 for name,data in sorted(pack.items()):z.writestr(name,data)
with ZipFile(out) as z:
 assert z.testzip() is None
 assert len(set(z.namelist()))==len(z.namelist())
print('BUILT',out,'bytes',out.stat().st_size,'flat FX restored',len(reverted), 'spear parts',len(model['elements']))
