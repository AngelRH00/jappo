#!/usr/bin/env python3
"""Build the offline English dictionary from official EDRDG distributions."""
import gzip
import hashlib
import json
import sqlite3
import urllib.request
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
CACHE = ROOT / '.cache'
ASSETS = ROOT / 'app/src/main/assets'
SOURCES = {
    'JMdict_e.gz': 'https://www.edrdg.org/pub/Nihongo/JMdict_e.gz',
    'kanjidic2.xml.gz': 'https://www.edrdg.org/kanjidic/kanjidic2.xml.gz',
}

def build():
    CACHE.mkdir(exist_ok=True)
    ASSETS.mkdir(parents=True, exist_ok=True)
    provenance = {}
    for name, url in SOURCES.items():
        destination = CACHE / name
        if not destination.exists():
            with urllib.request.urlopen(url, timeout=120) as source, destination.open('wb') as output:
                while chunk := source.read(1024 * 1024):
                    output.write(chunk)
        provenance[name] = {'url': url, 'sha256': hashlib.sha256(destination.read_bytes()).hexdigest()}
    staging = ASSETS / 'dictionary.tmp'
    staging.unlink(missing_ok=True)
    db = sqlite3.connect(staging)
    db.executescript('CREATE TABLE words(term TEXT NOT NULL, meaning TEXT NOT NULL); CREATE TABLE kanji(literal TEXT PRIMARY KEY, meaning TEXT, readings TEXT);')
    with gzip.open(CACHE / 'JMdict_e.gz', 'rb') as source:
        for event, element in ET.iterparse(source, events=('end',)):
            if element.tag != 'entry':
                continue
            terms = {node.text for node in element.findall('./k_ele/keb') + element.findall('./r_ele/reb') if node.text}
            senses = ['; '.join(node.text for node in sense.findall('gloss') if node.text) for sense in element.findall('sense')]
            meaning = '\n'.join(f'{index + 1}. {sense}' for index, sense in enumerate(senses) if sense)
            db.executemany('INSERT INTO words VALUES (?, ?)', [(term, meaning) for term in terms])
            element.clear()
    with gzip.open(CACHE / 'kanjidic2.xml.gz', 'rb') as source:
        for event, element in ET.iterparse(source, events=('end',)):
            if element.tag != 'character':
                continue
            meanings = [node.text for node in element.findall('.//meaning') if not node.get('m_lang') and node.text]
            readings = [node.text for node in element.findall('.//reading') if node.get('r_type') in ('ja_on', 'ja_kun') and node.text]
            db.execute('INSERT INTO kanji VALUES (?, ?, ?)', (element.findtext('literal'), '; '.join(meanings), ' / '.join(readings)))
            element.clear()
    db.execute('CREATE INDEX words_term ON words(term)')
    db.commit()
    counts = {table: db.execute(f'SELECT COUNT(*) FROM {table}').fetchone()[0] for table in ('words', 'kanji')}
    db.execute('VACUUM')
    assert db.execute('PRAGMA integrity_check').fetchone()[0] == 'ok'
    db.close()
    staging.replace(ASSETS / 'dictionary.sqlite')
    provenance['counts'] = counts
    (ASSETS / 'dictionary-provenance.json').write_text(json.dumps(provenance, indent=2) + '\n')
    print(counts)

if __name__ == '__main__':
    build()
