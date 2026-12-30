# Copyright (C) 2026 Amalgam Solucoes em TI Ltda.
# SPDX-License-Identifier: Apache-2.0
import sys,unittest
from pathlib import Path
from stable import know_poms
from frozen import read_lock, check_hashes

base, pin=Path(sys.argv[1]),sys.argv[2]
del sys.argv[1:3]
class Tests(unittest.TestCase):
    def test_pom(self):
        pom=next((base/'repository').rglob('KnowCodeXML-2.0.0.pom')).read_bytes()
        know_poms(pom,pom)
        beta=pom.replace(b'>3.0.0<',b'>3.0.0-beta.1<')
        for a,b in [(pom,beta),(beta,pom),(beta,beta)]:
            with self.assertRaises(ValueError):
                know_poms(a,b)
    def test_lock(self):
        lock=read_lock(base/'manifest.json',pin)
        hashes=lock['sha256']
        for k in hashes:
            with self.assertRaises(ValueError):
                check_hashes(lock,{**hashes,k:'0'*64})
        with self.assertRaises(ValueError):
            check_hashes(lock,{**hashes,'com/totalcross/totalcross-sdk/7.3.1/totalcross-sdk-7.3.1.jar':'0'*64})
unittest.main()
