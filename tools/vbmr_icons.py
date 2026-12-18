"""Griffon family icons: Downloads/VBMR*-icon.png (800 x 800 renders) -> SBW's vehicle icon (500 x 500, like vab_san_icon)
and the container icon (128 x 128, the vehicle cropped to its outline and centred, UrContainerIcon), and points each data
file's VehicleIcon at its own. Run from the -SBW-Ultima-Ratio root."""
import json
import os

from PIL import Image

SRC = os.path.expanduser('~/Downloads/')
ICONS = 'src/main/resources/assets/ultimaratio/textures/vehicle_icon/'
DATA = 'src/main/resources/data/ultimaratio/sbw/vehicles/'

for name, file in (('vbmr', 'VBMR-icon.png'), ('vbmr_san', 'VBMR-SAN-icon.png'), ('vbmr_mepac', 'VBMR-MEPAC-icon.png')):
    im = Image.open(SRC + file).convert('RGBA')
    im.resize((500, 500), Image.LANCZOS).save(f'{ICONS}{name}_icon.png')
    crop = im.crop(im.getbbox())
    crop.thumbnail((128, 128), Image.LANCZOS)
    box = Image.new('RGBA', (128, 128))
    box.paste(crop, ((128 - crop.width) // 2, (128 - crop.height) // 2))
    box.save(f'{ICONS}container/{name}.png')
    path = DATA + name + '.json'
    data = json.load(open(path, encoding='utf-8'))
    data['VehicleIcon'] = f'ultimaratio:textures/vehicle_icon/{name}_icon.png'
    json.dump(data, open(path, 'w', encoding='utf-8'), indent=2, ensure_ascii=False)
    print(name, crop.size)
