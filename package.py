import sys, io, zipfile, hashlib, configparser
from pathlib import Path

manifest = configparser.ConfigParser()
manifest.read('nemesis/NEMESIS.data')
version = manifest['nemesis']['package-version']
apk = Path(sys.argv[1])
assert zipfile.ZipFile(apk).testzip() is None
inner = io.BytesIO()
with zipfile.ZipFile(inner, 'w', zipfile.ZIP_DEFLATED) as z:
    z.write('nemesis/NEMESIS.data', 'NEMESIS.data')
    z.write('nemesis/start.sh', 'bin/start.sh')
    z.write(apk, 'app/ClimateMemory.apk')
    for path in [Path('LICENSE'), *Path('legal').glob('*.txt')]:
        z.write(path)
name = 'packages/climate.memory.zip'
out = Path('build') / f'Gen5WClimateMemory-{version}-USB.zip'
with zipfile.ZipFile(out,'w',zipfile.ZIP_STORED) as z:
    z.writestr('NEMESIS.data','[nemesis]\nversion=1.0\ntype=install\npath='+name+'\n')
    z.writestr(name,inner.getvalue())
with zipfile.ZipFile(out) as z:
    assert z.testzip() is None
    with zipfile.ZipFile(io.BytesIO(z.read(name))) as package:
        assert package.testzip() is None
        for key in ('app.0','service.0'):
            assert package.read(manifest[key]['path'])
print(hashlib.sha256(out.read_bytes()).hexdigest(),out)
