"""Üretilen watchface.xml dosyalarını WFF XSD'sine (XSD 1.1) karşı denetler.
Kullanım: python3 xsd_dogrula.py <watchface.xsd> <xml>..."""
import sys
import xmlschema

schema = xmlschema.XMLSchema11(sys.argv[1])
bad = 0
for f in sys.argv[2:]:
    errs = list(schema.iter_errors(f))
    print(("TAMAM " if not errs else "HATA  ") + f)
    for e in errs[:8]:
        bad += 1
        print("   ", e.reason, "@", e.path)
sys.exit(1 if bad else 0)
