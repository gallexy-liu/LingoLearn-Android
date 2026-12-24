import json,pathlib,unittest
ROOT=pathlib.Path(__file__).resolve().parents[1]/"app/src/main/assets"
class VocabularyTest(unittest.TestCase):
    def test_books(self):
        for name,n,examples in (("high_school",2123,2117),("gre",6590,6067)):
            words=json.loads((ROOT/(name+".json")).read_text())
            self.assertEqual(len(words),n)
            self.assertEqual(len({w["word"].casefold() for w in words}),n)
            self.assertEqual(sum(bool(w["example"]) for w in words),examples)
            for w in words:
                self.assertTrue(w["word"].strip() and w["zh"].strip())
                self.assertEqual(set(w),{"word","zh","en","phonetic","example","source","author","sentence_id"})
                self.assertTrue(all(isinstance(v,str) for v in w.values()))
                if w["example"]:
                    self.assertIn(w["source"],{"tatoeba","wordnet"})
                    self.assertTrue(w["author"].strip())
                    if w["source"]=="tatoeba":self.assertTrue(w["sentence_id"].isdigit())
                else:self.assertFalse(any(w[k] for k in ("source","author","sentence_id")))
    def test_known_entries(self):
        hs={w["word"].lower() for w in json.loads((ROOT/"high_school.json").read_text())}
        gre={w["word"].lower() for w in json.loads((ROOT/"gre.json").read_text())}
        self.assertNotIn("school",hs)
        self.assertNotIn("good",gre)
        self.assertIn("aberration",gre)
if __name__=="__main__":unittest.main()
