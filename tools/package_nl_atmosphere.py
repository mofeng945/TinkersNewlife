import base64
import json
import re
from pathlib import Path
from zipfile import ZIP_DEFLATED, ZipFile, ZipInfo


ROOT = Path(__file__).resolve().parents[1]
PACK = ROOT / 'NLAtmosphere'
VERSION = 'NLAtmosphere-1.0.0'
LANGUAGES = {'.vsh': 'glsl', '.fsh': 'glsl', '.glsl': 'glsl', '.lang': 'properties',
             '.properties': 'properties', '.mcmeta': 'json', '.md': 'markdown'}


def sources():
    files = [PACK / name for name in ('pack.mcmeta', 'pack.png', 'README.md', 'CHANGELOG.md', 'LICENSE')]
    files.extend(sorted(entry for entry in (PACK / 'shaders').rglob('*') if entry.suffix in LANGUAGES))
    content = {}
    for file in files:
        name = file.relative_to(PACK).as_posix()
        if file.suffix == '.png':
            content[name] = file.read_bytes()
        else:
            content[name] = file.read_text(encoding='utf-8').encode('utf-8')
    if json.loads(content['pack.mcmeta'])['pack']['pack_format'] != 15:
        raise ValueError('Expected pack_format 15')
    dimensions = content['shaders/dimension.properties'].decode('utf-8')
    folders = [''] + [folder + '/' for folder in re.findall(r'^dimension\.([\w-]+)=', dimensions, re.M)]
    root_stages = [name[8:] for name in content if name.count('/') == 1 and name.endswith(('.vsh', '.fsh'))]
    for folder in folders:
        for stage in root_stages:
            if 'shaders/' + folder + stage not in content:
                raise ValueError(f'Missing entry point: {folder}{stage}')
    settings = content['shaders/lib/settings.glsl'].decode('utf-8')
    options = set(re.findall(r'^(?://)?#define (\w+)', settings, re.M))
    properties = content['shaders/shaders.properties'].decode('utf-8')
    controls = {key for line in properties.splitlines() if line.startswith('screen.')
                for key in line.split('=', 1)[1].split()}
    if controls != options:
        raise ValueError(f'Settings/menu mismatch: {controls ^ options}')
    expected = {'option.' + key for key in options}
    expected.update('screen.' + group for group in re.findall(r'\[(\w+)\]', properties))
    expected.update(re.findall(r'^(profile\.\w+)=', properties, re.M))
    for locale in ('en_US', 'zh_CN'):
        lines = content[f'shaders/lang/{locale}.lang'].decode('utf-8').splitlines()
        labels = [line.split('=', 1)[0] for line in lines if '=' in line]
        if len(labels) != len(set(labels)) or not expected.issubset(labels):
            raise ValueError(f'{locale}: duplicate keys or missing {expected.difference(labels)}')
    for name, data in content.items():
        if name.endswith(('.vsh', '.fsh', '.glsl')):
            for include in re.findall(r'^#include "/([^"]+)"', data.decode('utf-8'), re.MULTILINE):
                if 'shaders/' + include not in content:
                    raise ValueError(f'{name}: missing {include}')
    return content


def package(content):
    target = ROOT / f'{VERSION}.zip'
    with ZipFile(target, 'w') as archive:
        for name, data in content.items():
            archive.writestr(ZipInfo(name), data, compress_type=ZIP_DEFLATED, compresslevel=9)
    with ZipFile(target) as archive:
        if archive.testzip() or {name: archive.read(name) for name in archive.namelist()} != content:
            raise ValueError('ZIP verification failed')
    print(f'{target}: {len(content)} files, {target.stat().st_size} bytes')


def listing(content):
    target = ROOT / 'build' / f'{VERSION}-M1-M4.md'
    target.parent.mkdir(exist_ok=True)
    with target.open('w', encoding='utf-8', newline='\n') as output:
        output.write(f'# {VERSION} · M1–M4 完整交付文件\n\n')
        for name, data in content.items():
            language = LANGUAGES.get(Path(name).suffix, 'text')
            output.write(f'## `NLAtmosphere/{name}`\n\n')
            if name == 'pack.png':
                output.write('PNG · Base64\n\n')
                text = base64.b64encode(data).decode('ascii')
            else:
                text = data.decode('utf-8')
            output.write(f'```{language}\n{text.rstrip(chr(10))}\n```\n\n')
    print(target)


if __name__ == '__main__':
    content = sources()
    package(content)
    listing(content)
