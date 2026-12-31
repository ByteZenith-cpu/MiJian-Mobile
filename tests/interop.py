import sys,subprocess,os,base64
from pathlib import Path
sys.path.insert(0,sys.argv[1])
import message_codec as desktop
from Crypto.PublicKey import ECC
key = ECC.generate(curve='Curve25519')
mobile = ECC.generate(curve='Curve25519')
payload = desktop.seal('电脑发给手机🙂',desktop.card(mobile),key)
bc = sys.argv[2]
subprocess.run(['javac','-encoding','UTF-8','-cp',bc,'-d','build/test','Mail.java','tests/Interop.java'],check=True)
reply = subprocess.check_output(['java','-cp','build/test'+os.pathsep+bc,'fun.mijian.ime.Interop',
    base64.b64encode(mobile.seed).decode(),payload],text=True).strip()
assert desktop.read(reply,key)==('手机回复电脑📩',desktop.card(mobile))
print('MJA1 + MJC1 bidirectional OK')
