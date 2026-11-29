import sqlite3
import unittest
from pathlib import Path

class DictionaryTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.db = sqlite3.connect(Path(__file__).resolve().parents[1] / 'app/src/main/assets/dictionary.sqlite')
    def test_integrity(self):
        self.assertEqual('ok', self.db.execute('pragma integrity_check').fetchone()[0])
    def test_feel(self):
        rows = self.db.execute('select meaning from words where term=?', ('感じる',)).fetchall()
        self.assertTrue(any('feel' in row[0] for row in rows))
    def test_kanji(self):
        result = self.db.execute('select meaning, readings from kanji where literal=?', ('感',)).fetchone()
        self.assertIn('カン', result[1])
        self.assertTrue(result[0])
    def test_missing(self):
        self.assertEqual([], self.db.execute('select meaning from words where term=?', ('zz_nonexistent_zz',)).fetchall())
    @classmethod
    def tearDownClass(cls):
        cls.db.close()

if __name__ == '__main__': unittest.main()
