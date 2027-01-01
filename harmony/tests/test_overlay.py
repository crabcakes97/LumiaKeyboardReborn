import json, pathlib, tempfile, subprocess, unittest
ROOT = pathlib.Path(__file__).resolve().parents[1]
class OverlayTest(unittest.TestCase):
    def make(self, root):
        (root/'AppScope').mkdir()
        (root/'AppScope/app.json5').write_text('{}')
        p=root/'entry/src/main'
        (p/'resources/base/profile').mkdir(parents=True)
        (p/'module.json5').write_text('{"module":{"name":"entry","abilities":[{"name":"EntryAbility"}]}}')
        (p/'resources/base/profile/main_pages.json').write_text('{"src":["pages/Index"]}')
        return p
    def apply(self, project, *args):
        return subprocess.run(['python3',str(ROOT/'tools/apply_overlay.py'),str(project),*args],capture_output=True,text=True)
    def test_dry_apply_and_idempotence(self):
        with tempfile.TemporaryDirectory() as t:
            root=pathlib.Path(t); p=self.make(root)
            old=(p/'module.json5').read_bytes()
            self.assertEqual(self.apply(root).returncode,0)
            self.assertEqual((p/'module.json5').read_bytes(),old)
            self.assertEqual(self.apply(root,'--apply').returncode,0)
            m=json.loads((p/'module.json5').read_text())['module']
            self.assertEqual(m['abilities'][0]['name'],'EntryAbility')
            self.assertEqual(len(m['extensionAbilities']),1)
            self.assertEqual(m['extensionAbilities'][0]['type'],'inputMethod')
            self.assertTrue((p/'ets/ime/Service.ets').is_file())
            self.assertEqual(self.apply(root,'--apply').returncode,0)
            self.assertEqual(len(json.loads((p/'module.json5').read_text())['module']['extensionAbilities']),1)
    def test_conflict_fail_closed(self):
        with tempfile.TemporaryDirectory() as t:
            root=pathlib.Path(t); p=self.make(root)
            service=p/'ets/ime/Service.ets';service.parent.mkdir(parents=True); service.write_text('mine')
            old=(p/'module.json5').read_bytes()
            self.assertNotEqual(self.apply(root,'--apply').returncode,0)
            self.assertEqual(service.read_text(),'mine')
            self.assertEqual((p/'module.json5').read_bytes(),old)
if __name__=='__main__':
    unittest.main(verbosity=2)
