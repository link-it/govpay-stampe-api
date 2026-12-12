#!/usr/bin/env python3
import sys
import json
import csv
import html as html_module
import xml.etree.ElementTree as ET
import urllib.request
import urllib.error
from pathlib import Path
from collections import defaultdict

# Categorie e nomi di licenza usati piu' volte
APACHE_2 = 'Apache-2.0'
EPL_2 = 'EPL-2.0'
BSD_3 = 'BSD-3-Clause'
EPL_1 = 'EPL-1.0'
LGPL_21 = 'LGPL-2.1'
GPL_2_CE = 'GPL-2.0-with-CE'
MPL_2 = 'MPL-2.0'
MIT = 'MIT'
BSD_2 = 'BSD-2-Clause'
EDL_1 = 'EDL-1.0'
LGPL_21_PIU = 'LGPL-2.1+'
GPL_2_FOSS = 'GPL-2.0-with-FOSS-exception'
CC0 = 'CC0-1.0'
BSD = 'BSD'
LGPL = 'LGPL'
GPL_2 = 'GPL-2.0'
GPL_3 = 'GPL-3.0'
CDDL = 'CDDL'
CDDL_11 = 'CDDL-1.1'
CDDL_GPL_2_CE = 'CDDL/GPL-2.0-with-CE'
ISC = 'ISC'
BOUNCY_CASTLE = 'Bouncy-Castle'
APACHE_2_NOME = 'Apache License, Version 2.0'
APACHE_2_URL = 'https://www.apache.org/licenses/LICENSE-2.0'
UNKNOWN = 'Unknown'


def _lic(gplv3_compatible, enterprise_safe, category):
    """Voce del database di compatibilita'."""
    return {'gplv3_compatible': gplv3_compatible, 'enterprise_safe': enterprise_safe, 'category': category}


# Database esteso compatibilità licenze
LICENSE_COMPATIBILITY = {
    # Apache Licenses - tutte le varianti
    APACHE_2_NOME: _lic(True, True, APACHE_2),
    'Apache License, version 2.0': _lic(True, True, APACHE_2),
    'The Apache Software License, Version 2.0': _lic(True, True, APACHE_2),
    'Apache Software License, Version 2.0': _lic(True, True, APACHE_2),
    'Apache Software License - Version 2.0': _lic(True, True, APACHE_2),
    'Apache 2.0': _lic(True, True, APACHE_2),
    'Apache 2': _lic(True, True, APACHE_2),
    'Apache License 2.0': _lic(True, True, APACHE_2),
    APACHE_2: _lic(True, True, APACHE_2),
    'Apache License Version 2.0': _lic(True, True, APACHE_2),
    'The Apache License, Version 2.0': _lic(True, True, APACHE_2),

    # MIT
    'MIT License': _lic(True, True, MIT),
    'The MIT License': _lic(True, True, MIT),
    MIT: _lic(True, True, MIT),

    # BSD variants
    'BSD License': _lic(True, True, BSD),
    'BSD License 2.0': _lic(True, True, BSD_2),
    'BSD 3-Clause License': _lic(True, True, BSD_3),
    'BSD 3-clause License w/nuclear disclaimer': _lic(True, True, BSD_3),
    BSD_3: _lic(True, True, BSD_3),
    'The BSD License': _lic(True, True, BSD),
    'New BSD License': _lic(True, True, BSD_3),
    BSD_2: _lic(True, True, BSD_2),
    'The BSD 2-Clause License': _lic(True, True, BSD_2),
    'The BSD 3-Clause License': _lic(True, True, BSD_3),
    'BSD License 3': _lic(True, True, BSD_3),

    # Eclipse licenses
    'Eclipse Public License - v 1.0': _lic(False, True, EPL_1),
    'Eclipse Public License v1.0': _lic(False, True, EPL_1),
    'Eclipse Public License 1.0': _lic(False, True, EPL_1),
    EPL_1: _lic(False, True, EPL_1),

    'Eclipse Public License - v 2.0': _lic(True, True, EPL_2),
    'Eclipse Public License - Version 2.0': _lic(True, True, EPL_2),
    'Eclipse Public License v2.0': _lic(True, True, EPL_2),
    'Eclipse Public License v. 2.0': _lic(True, True, EPL_2),
    'Eclipse Public License 2.0': _lic(True, True, EPL_2),
    'EPL 2.0': _lic(True, True, EPL_2),
    EPL_2: _lic(True, True, EPL_2),

    # EPL-2.0 with GPL Classpath Exception (dual license comune in Jakarta EE)
    'EPL-2.0 OR GPL-2.0 WITH Classpath-exception-2.0': _lic(True, True, EPL_2),
    'Eclipse Public License v. 2.0 or GNU GPL v2+ with Classpath exception': _lic(True, True, EPL_2),
    'EPL 2.0 OR GPL 2.0 WITH Classpath-exception-2.0': _lic(True, True, EPL_2),

    'Eclipse Distribution License - v 1.0': _lic(True, True, EDL_1),
    'Eclipse Distribution License v1.0': _lic(True, True, EDL_1),
    'EDL 1.0': _lic(True, True, EDL_1),

    # LGPL - compatibile con GPLv3 e Enterprise
    'GNU Lesser General Public License': _lic(True, True, LGPL),
    'GNU Lesser General Public Licence': _lic(True, True, LGPL),  # UK spelling
    'Lesser General Public License, version 3 or greater': _lic(True, True, 'LGPL-3.0+'),
    'LGPL 2.1': _lic(True, True, LGPL_21),
    'GNU Lesser General Public License, Version 2.1': _lic(True, True, LGPL_21),
    'GNU LESSER GENERAL PUBLIC LICENSE, Version 2.1': _lic(True, True, LGPL_21),
    LGPL_21: _lic(True, True, LGPL_21),
    LGPL_21_PIU: _lic(True, True, LGPL_21_PIU),
    'GNU Library General Public License v2.1 or later': _lic(True, True, LGPL_21_PIU),
    'GNU Lesser General Public License v2.1 or later': _lic(True, True, LGPL_21_PIU),

    # GPL
    'GNU General Public License, version 2': _lic(False, False, GPL_2),
    GPL_2: _lic(False, False, GPL_2),
    'GNU General Public License v3.0': _lic(True, False, GPL_3),
    GPL_3: _lic(True, False, GPL_3),

    # GPL v2 con FOSS Exception (usato da MySQL Connector/J) - enterprise safe per uso con FOSS
    'The GNU General Public License, v2 with Universal FOSS Exception, v1.0': _lic(True, True, GPL_2_FOSS),
    'GPLv2 with FOSS exception': _lic(True, True, GPL_2_FOSS),
    'GPL-2.0 with FOSS exception': _lic(True, True, GPL_2_FOSS),

    # GPL v2 con Classpath Exception - enterprise safe (linking exception)
    'GPL2 w/ CPE': _lic(True, True, GPL_2_CE),
    'GPLv2 with Classpath Exception': _lic(True, True, GPL_2_CE),
    'GNU General Public License, version 2 with the GNU Classpath Exception': _lic(True, True, GPL_2_CE),
    'GPL-2.0-with-classpath-exception': _lic(True, True, GPL_2_CE),

    # Mozilla Public License - compatibile
    'Mozilla Public License Version 2.0': _lic(True, True, MPL_2),
    'Mozilla Public License, Version 2.0': _lic(True, True, MPL_2),
    'MPL 2.0': _lic(True, True, MPL_2),
    MPL_2: _lic(True, True, MPL_2),

    # CDDL (all variants)
    'Common Development and Distribution License': _lic(False, True, CDDL),
    'CDDL-1.0': _lic(False, True, 'CDDL-1.0'),
    CDDL_11: _lic(False, True, CDDL_11),
    'CDDL 1.1': _lic(False, True, CDDL_11),
    CDDL: _lic(False, True, CDDL),

    # CDDL with GPL dual licenses (can choose either license, so enterprise safe)
    'CDDL+GPL License': _lic(True, True, 'CDDL+GPL'),
    'CDDL/GPLv2+CE': _lic(True, True, CDDL_GPL_2_CE),

    # Multi-license (Apache + CDDL + EPL) - used by Tomcat Servlet API
    'Apache License, Version 2.0 and Common Development And Distribution License (CDDL) Version 1.0 and Eclipse Public License - v 2.0': _lic(True, True, 'Apache-2.0+CDDL+EPL-2.0'),

    # Common Public License
    'CPL': _lic(False, True, 'CPL'),
    'Common Public License Version 1.0': _lic(False, True, 'CPL-1.0'),

    # ISC
    ISC: _lic(True, True, ISC),
    'ISC License': _lic(True, True, ISC),

    # Bouncy Castle License - MIT-style permissive license
    'Bouncy Castle Licence': _lic(True, True, BOUNCY_CASTLE),
    'Bouncy Castle License': _lic(True, True, BOUNCY_CASTLE),

    # Public Domain / CC0
    CC0: _lic(True, True, CC0),
    'Public Domain, per Creative Commons CC0': _lic(True, True, CC0),
    'CC0': _lic(True, True, CC0),

    # MIT-0 (MIT No Attribution)
    'MIT-0': _lic(True, True, 'MIT-0'),

    # CDDL + GPLv2 with classpath exception
    'CDDL + GPLv2 with classpath exception': _lic(True, True, CDDL_GPL_2_CE),

    # Oracle Free Use Terms and Conditions (FUTC) - used by Oracle JDBC drivers
    'Oracle Free Use Terms and Conditions (FUTC)': _lic(True, True, 'Oracle-FUTC'),
}

# Artifact tipicamente solo per test
TEST_ARTIFACTS = {
    'junit:junit',
    'org.junit.jupiter:junit-jupiter',
    'org.junit.jupiter:junit-jupiter-api',
    'org.junit.jupiter:junit-jupiter-engine',
    'org.junit.jupiter:junit-jupiter-params',
    'org.junit.platform:junit-platform-commons',
    'org.junit.platform:junit-platform-engine',
    'org.mockito:mockito-core',
    'org.mockito:mockito-junit-jupiter',
    'org.hamcrest:hamcrest',
    'org.hamcrest:hamcrest-core',
    'org.xmlunit:xmlunit-core',
    'org.xmlunit:xmlunit-legacy',
    'org.xmlunit:xmlunit-placeholders',
    'org.assertj:assertj-core',
    'org.springframework.boot:spring-boot-starter-test',
    'org.springframework.security:spring-security-test',
    'org.springframework.ws:spring-ws-test'
}

POM_NAMESPACES = {'maven': 'http://maven.apache.org/POM/4.0.0'}

UNKNOWN_COMPATIBILITY = {'gplv3_compatible': None, 'enterprise_safe': None, 'category': UNKNOWN}


def normalize_license_name(license_name):
    """Normalize license name by removing extra whitespace and newlines"""
    if not license_name:
        return UNKNOWN
    # Replace newlines and multiple spaces with a single space
    normalized = ' '.join(license_name.split())
    return normalized


def infer_license_from_project_knowledge(group_id, artifact_id):
    """
    Infer license based on well-known groupId patterns when POM lacks license info.
    This is a fallback for artifacts from major projects with established licensing.
    Returns a license dict or None.
    """
    # Well-known artifacts with missing POM license info
    known_artifacts = {
        'xalan:xalan': {'name': APACHE_2_NOME, 'url': APACHE_2_URL, 'note': 'Apache Xalan project'},
        'xalan:serializer': {'name': APACHE_2_NOME, 'url': APACHE_2_URL, 'note': 'Apache Xalan project'},
        'xerces:xercesImpl': {'name': APACHE_2_NOME, 'url': APACHE_2_URL, 'note': 'Apache Xerces project'},
        'xml-apis:xml-apis': {'name': APACHE_2_NOME, 'url': APACHE_2_URL, 'note': 'Apache XML Commons project'},
        'net.sourceforge.barbecue:barbecue': {'name': 'BSD License', 'url': 'https://opensource.org/licenses/BSD-3-Clause', 'note': 'Barbecue barcode library'},
    }

    # Check exact match
    key = f"{group_id}:{artifact_id}"
    if key in known_artifacts:
        lic_info = known_artifacts[key]
        print(f"  ✓ License inferred from project knowledge: {lic_info['name']} ({lic_info['note']})")
        return [{
            'name': lic_info['name'],
            'url': lic_info['url'],
            'file': '',
            'source': 'inferred'
        }]

    # Check if it's an Apache groupId pattern
    if group_id.startswith('org.apache.') or group_id == 'apache':
        print("  ✓ License inferred from Apache groupId pattern: Apache License 2.0")
        return [{
            'name': APACHE_2_NOME,
            'url': APACHE_2_URL,
            'file': '',
            'source': 'inferred-pattern'
        }]

    return None


def _pom_child(elem, tag):
    """Figlio del POM con il namespace Maven o, se manca, senza namespace."""
    child = elem.find(f'maven:{tag}', POM_NAMESPACES)
    return child if child is not None else elem.find(tag)


def _pom_children(elem, tag):
    """Figli del POM con il namespace Maven o, se non ce ne sono, senza namespace."""
    return elem.findall(f'maven:{tag}', POM_NAMESPACES) or elem.findall(tag)


def _download_pom(group_id, artifact_id, version):
    """Scarica e analizza il POM di un artifact da Maven Central."""
    # Convert groupId to path (e.g., org.apache.xalan -> org/apache/xalan)
    group_path = group_id.replace('.', '/')
    pom_url = f"https://repo1.maven.org/maven2/{group_path}/{artifact_id}/{version}/{artifact_id}-{version}.pom"

    print(f"  Fetching license info from Maven Central: {group_id}:{artifact_id}:{version}")

    with urllib.request.urlopen(pom_url, timeout=10) as response:
        pom_content = response.read()

    return ET.fromstring(pom_content)


def _pom_licenses(root):
    """Licenze dichiarate nel POM, con il nome normalizzato."""
    licenses_elem = _pom_child(root, 'licenses')
    if licenses_elem is None:
        return []
    licenses = []
    for lic in _pom_children(licenses_elem, 'license'):
        name_elem = _pom_child(lic, 'name')
        url_elem = _pom_child(lic, 'url')
        if name_elem is not None and name_elem.text:
            licenses.append({
                'name': normalize_license_name(name_elem.text),
                'url': url_elem.text if url_elem is not None else '',
                'file': '',
                'source': 'maven-central'
            })
    return licenses


def _pom_parent(root):
    """Coordinate (groupId, artifactId, version) del POM padre, o None."""
    parent_elem = _pom_child(root, 'parent')
    if parent_elem is None:
        return None
    coordinates = [_pom_child(parent_elem, tag) for tag in ('groupId', 'artifactId', 'version')]
    if any(c is None for c in coordinates):
        return None
    return tuple(c.text for c in coordinates)


def fetch_license_from_maven_central(group_id, artifact_id, version):
    """
    Fetch license information from Maven Central POM
    Returns a list of license dictionaries or None if not found
    """
    try:
        root = _download_pom(group_id, artifact_id, version)

        licenses = _pom_licenses(root)
        if licenses:
            print(f"  ✓ Found license from Maven Central: {licenses[0]['name']}")
            return licenses

        # If no licenses found in direct POM, try parent POM
        parent = _pom_parent(root)
        if parent is not None:
            print(f"  → Checking parent POM: {parent[0]}:{parent[1]}")
            return fetch_license_from_maven_central(*parent)

    except urllib.error.HTTPError as e:
        print(f"  ✗ HTTP error fetching POM: {e.code}")
    except urllib.error.URLError as e:
        print(f"  ✗ URL error fetching POM: {e.reason}")
    except ET.ParseError as e:
        print(f"  ✗ Error parsing POM XML: {e}")
    except Exception as e:
        print(f"  ✗ Unexpected error fetching license: {e}")

    return None


def _text(elem, tag, default):
    """Testo del figlio indicato, o il valore predefinito se il figlio manca."""
    child = elem.find(tag)
    return child.text if child is not None else default


def parse_licenses_xml(xml_path):
    """Parse il file licenses.xml generato da Maven"""
    tree = ET.parse(xml_path)
    root = tree.getroot()
    dependencies = []

    for dep in root.findall('.//dependency'):
        licenses = []
        for lic in dep.findall('.//license'):
            licenses.append({
                # Normalize the license name to handle multi-line strings
                'name': normalize_license_name(_text(lic, 'name', 'unknown')),
                'url': _text(lic, 'url', ''),
                'file': _text(lic, 'file', '')
            })

        dependencies.append({
            'groupId': _text(dep, 'groupId', 'unknown'),
            'artifactId': _text(dep, 'artifactId', 'unknown'),
            'version': _text(dep, 'version', 'unknown'),
            'licenses': licenses
        })

    return dependencies


def load_exceptions(exceptions_file=None):
    """Carica le eccezioni di licenza da file JSON"""
    exceptions = {}
    excluded_artifacts = set()

    if exceptions_file and Path(exceptions_file).exists():
        with open(exceptions_file, 'r') as f:
            data = json.load(f)
            for exc in data.get('exceptions', []):
                key = f"{exc['groupId']}:{exc.get('artifactId', '*')}"
                exceptions[key] = exc
                if exc.get('exclude_from_reports', False):
                    excluded_artifacts.add(key)
        print(f"Caricate {len(exceptions)} eccezioni dal file {exceptions_file}")
    else:
        print(f"File eccezioni non trovato: {exceptions_file}")

    return exceptions, excluded_artifacts


def matches_exception(group_id, artifact_id, exceptions):
    """Verifica se un artifact corrisponde a un'eccezione"""
    # Check exact match
    exact_key = f"{group_id}:{artifact_id}"
    if exact_key in exceptions:
        return exceptions[exact_key]

    # Check wildcard match
    wildcard_key = f"{group_id}:*"
    if wildcard_key in exceptions:
        return exceptions[wildcard_key]

    return None


def _filter_dependencies(dependencies, exceptions):
    """Toglie le dipendenze di test e quelle escluse dalle eccezioni."""
    filtered_dependencies = []
    excluded_count = 0
    excluded_by_exception = 0

    for dep in dependencies:
        artifact_key = f"{dep['groupId']}:{dep['artifactId']}"

        # Check if excluded by exception
        exception = matches_exception(dep['groupId'], dep['artifactId'], exceptions)
        if exception and exception.get('exclude_from_reports', False):
            excluded_by_exception += 1
            print(f"  Escluso per eccezione: {artifact_key} - {exception['reason']}")
            continue

        # Check if test artifact
        if artifact_key in TEST_ARTIFACTS:
            excluded_count += 1
            print(f"  Escluso (test scope): {artifact_key}")
            continue

        filtered_dependencies.append(dep)

    print(f"Dipendenze dopo esclusioni: {len(filtered_dependencies)} ({excluded_count} test, {excluded_by_exception} per eccezione)")
    return filtered_dependencies


def _compatibility_score(compat):
    """Priorita': GPLv3 + Enterprise > solo Enterprise > solo GPLv3 > nessuno."""
    score = 0
    if compat['gplv3_compatible'] is True:
        score += 2
    if compat['enterprise_safe'] is True:
        score += 1
    return score


def _choose_license(licenses, best):
    """
    Dual/multiple licensing: sceglie la licenza piu' compatibile.
    best e' la tupla (licenza, compatibilita', score) da cui partire; restituisce la nuova tupla
    e i nomi di tutte le licenze.
    """
    best_license, best_compatibility, best_score = best
    all_license_names = []
    for lic in licenses:
        lic_name = lic.get('name', UNKNOWN)
        all_license_names.append(lic_name)
        compat = LICENSE_COMPATIBILITY.get(lic_name, {
            'gplv3_compatible': None,
            'enterprise_safe': None,
            'category': lic_name
        })
        score = _compatibility_score(compat)
        if score > best_score:
            best_score = score
            best_license = lic
            best_compatibility = compat
    return (best_license, best_compatibility, best_score), all_license_names


def _is_unknown(license_info):
    return license_info is None or license_info.get('name') == UNKNOWN


def _resolve_license(dep):
    """
    Licenza scelta per la dipendenza e nomi di tutte le sue licenze. Se manca, la cerca su Maven Central
    e poi tra i progetti noti; aggiorna dep['licenses'] con quelle trovate.
    """
    group_id = dep['groupId']
    artifact_id = dep['artifactId']
    best, all_license_names = _choose_license(dep['licenses'], (None, None, -1))
    if not _is_unknown(best[0]):
        return best[0], best[1], all_license_names

    print(f"  ⚠️ No license found for {group_id}:{artifact_id}, attempting to fetch from Maven Central...")
    fetched_licenses = fetch_license_from_maven_central(group_id, artifact_id, dep['version'])

    # If Maven Central didn't have it, try inferring from project knowledge
    if not fetched_licenses:
        print("  → Attempting to infer license from project knowledge...")
        fetched_licenses = infer_license_from_project_knowledge(group_id, artifact_id)

    if fetched_licenses:
        # Aggiungi le licenze recuperate alla lista delle licenze della dipendenza
        dep['licenses'] = fetched_licenses
        best, all_license_names = _choose_license(fetched_licenses, best)

    # Se ancora non abbiamo una licenza, usa Unknown
    if _is_unknown(best[0]):
        print(f"  ✗ Could not determine license for {group_id}:{artifact_id}")
        return {'name': UNKNOWN, 'url': '', 'file': ''}, dict(UNKNOWN_COMPATIBILITY), [UNKNOWN]
    return best[0], best[1], all_license_names


def _copy_license_file(license_file, licenses_dir, artifact_dir, artifact_label):
    """Copia il file di licenza scaricato da Maven, se esiste."""
    if not license_file or not licenses_dir.exists():
        return
    license_source = licenses_dir / license_file
    if license_source.exists():
        target_license = artifact_dir / 'LICENSE.txt'
        try:
            target_license.write_text(license_source.read_text(encoding='utf-8', errors='ignore'))
        except Exception as e:
            print(f"Errore copiando licenza per {artifact_label}: {e}")


# Motivi dei problemi: (con eccezione e licenza incompatibile, con eccezione e non classificata,
# senza eccezione e incompatibile, senza eccezione e non classificata)
GPLV3_REASONS = ("GPLv3 incompatibile", "licenza non classificata per GPLv3",
                 "incompatibile con GPLv3", "licenza non classificata per GPLv3")
ENTERPRISE_REASONS = ("enterprise unsafe", "licenza non classificata per Enterprise",
                      "problematico per uso enterprise", "licenza non classificata per Enterprise")


def _collect_issue(artifact_key, license_name, compatible, exception, reasons, issues):
    """Un aspetto di compatibilita' (GPLv3 o Enterprise) non soddisfatto: stampato se gestito da eccezione, altrimenti raccolto."""
    if compatible is True:
        return
    offset = 0 if compatible is False else 1
    if exception:
        print(f"  ⚠️ Eccezione gestita: {artifact_key} - {license_name} ({reasons[offset]}) - Motivo: {exception['reason']}")
    else:
        issues.append(f"{artifact_key} - {license_name} ({reasons[2 + offset]})")


def _collect_issues(artifact_key, license_name, compatibility, exception, gplv3_issues, enterprise_issues):
    """Problemi di compatibilita' GPLv3 ed Enterprise: stampa quelli gestiti da eccezione, raccoglie gli altri."""
    gplv3_compat = compatibility['gplv3_compatible']
    enterprise_safe = compatibility['enterprise_safe']

    # Se entrambi sono None, conta come un unico problema "unknown"
    if gplv3_compat is None and enterprise_safe is None:
        if exception:
            print(f"  ⚠️ Eccezione gestita: {artifact_key} - {license_name} (licenza sconosciuta/non classificata) - Motivo: {exception['reason']}")
        else:
            gplv3_issues.append(f"{artifact_key} - {license_name} (licenza sconosciuta/non classificata)")
        return

    _collect_issue(artifact_key, license_name, gplv3_compat, exception, GPLV3_REASONS, gplv3_issues)
    _collect_issue(artifact_key, license_name, enterprise_safe, exception, ENTERPRISE_REASONS, enterprise_issues)


def _analyze_dependency(dep, exceptions, output_dir, licenses_dir):
    """Analizza una dipendenza: scrive licenza e metadata e restituisce la riga del report e la licenza scelta."""
    group_id = dep['groupId']
    artifact_id = dep['artifactId']
    version = dep['version']
    artifact_key = f"{group_id}:{artifact_id}"

    best_license, compatibility, all_license_names = _resolve_license(dep)
    license_name = best_license['name']

    # Se c'è dual licensing, mostra tutte le licenze nel nome
    if len(all_license_names) > 1:
        display_license = ' OR '.join(all_license_names)
        print(f"  Dual license per {artifact_key}: {display_license} -> Usando: {license_name}")
    else:
        display_license = license_name

    # Organizza per groupId/artifactId
    artifact_dir = output_dir / group_id.replace('.', '/') / artifact_id
    artifact_dir.mkdir(parents=True, exist_ok=True)
    _copy_license_file(best_license.get('file', ''), licenses_dir, artifact_dir, artifact_key)

    # Salva metadata
    metadata = {
        'groupId': group_id,
        'artifactId': artifact_id,
        'version': version,
        'license': license_name,
        'license_category': compatibility['category'],
        'gplv3_compatible': compatibility['gplv3_compatible'],
        'enterprise_safe': compatibility['enterprise_safe'],
        'all_licenses': dep['licenses']
    }
    with open(artifact_dir / 'metadata.json', 'w') as f:
        json.dump(metadata, f, indent=2)

    # Check se c'è un'eccezione per questo artifact
    exception = matches_exception(group_id, artifact_id, exceptions)
    managed_exception = exception is not None and not exception.get('exclude_from_reports', False)

    result = {
        'groupId': group_id,
        'artifactId': artifact_id,
        'version': version,
        'license': display_license,  # Mostra tutte le licenze se dual licensing
        'license_category': compatibility['category'],
        'gplv3_compatible': compatibility['gplv3_compatible'],
        'enterprise_safe': compatibility['enterprise_safe'],
        'has_exception': managed_exception,
        'exception_reason': exception['reason'] if managed_exception else None
    }
    return result, license_name, compatibility, exception


def _print_outcome(results, license_counts, gplv3_issues, enterprise_issues, output_dir):
    """Stampa l'esito dell'analisi; restituisce l'exit code (1 se ci sono problemi non gestiti)."""
    print("\nAnalisi completata:")
    print(f"  - Artifacts processati: {len(results)}")
    print(f"  - Tipi di licenza trovati: {len(license_counts)}")
    print(f"  - Problemi di compatibilità GPLv3 NON gestiti: {len(gplv3_issues)}")
    print(f"  - Problemi di compatibilità Enterprise NON gestiti: {len(enterprise_issues)}")
    print(f"  - Report salvati in: {output_dir}/")

    if not gplv3_issues and not enterprise_issues:
        print("\n✅ Tutte le licenze sono compatibili o gestite tramite eccezioni")
        return 0

    error_messages = []
    if gplv3_issues:
        error_messages.append(f"{len(gplv3_issues)} problemi di compatibilità GPLv3")
    if enterprise_issues:
        error_messages.append(f"{len(enterprise_issues)} problemi di compatibilità Enterprise (ShareAlike/Copyleft)")

    print(f"\n❌ Trovati: {' e '.join(error_messages)}")

    for title, issues in (("Problemi GPLv3", gplv3_issues), ("Problemi Enterprise", enterprise_issues)):
        if issues:
            print(f"\n{title}:")
            for issue in issues:
                print(f"  - {issue}")

    return 1


def analyze_licenses(exceptions_file=None):
    """Analizza le licenze dal file XML generato da Maven"""
    xml_path = Path('target/generated-resources/licenses.xml')
    if not xml_path.exists():
        print(f"File {xml_path} non trovato!")
        return 1

    print(f"Parsing {xml_path}...")
    dependencies = parse_licenses_xml(xml_path)
    print(f"Trovate {len(dependencies)} dipendenze totali")

    # Carica eccezioni
    exceptions, _ = load_exceptions(exceptions_file)

    # Filtra le dipendenze test e quelle escluse dalle eccezioni
    dependencies = _filter_dependencies(dependencies, exceptions)

    results = []
    license_counts = defaultdict(int)
    gplv3_issues = []
    enterprise_issues = []
    artifacts_by_license = defaultdict(list)

    # Crea directory output
    output_dir = Path('third-party-licenses')
    output_dir.mkdir(exist_ok=True)
    licenses_dir = Path('target/generated-resources/licenses')

    for dep in dependencies:
        result, license_name, compatibility, exception = _analyze_dependency(dep, exceptions, output_dir, licenses_dir)
        results.append(result)
        license_category = compatibility['category']
        license_counts[license_category] += 1
        artifacts_by_license[license_category].append(f"{dep['groupId']}:{dep['artifactId']}:{dep['version']}")
        _collect_issues(f"{dep['groupId']}:{dep['artifactId']}", license_name, compatibility, exception, gplv3_issues, enterprise_issues)

    # Genera report JSON nella directory third-party-licenses
    report_data = {
        'artifacts': results,
        'summary': {
            'total_artifacts': len(results),
            'license_counts': dict(license_counts),
            'artifacts_by_license': dict(artifacts_by_license),
            # Combina tutti i problemi per il report (mantenendo retrocompatibilità)
            'compatibility_issues': gplv3_issues + enterprise_issues
        }
    }

    with open(output_dir / 'license-summary.json', 'w') as f:
        json.dump(report_data, f, indent=2)

    # Genera CSV per Excel
    generate_csv_report(results, output_dir)
    # Genera report HTML
    generate_html_report(report_data, output_dir)
    # Genera report Markdown
    generate_markdown_report(report_data, output_dir)

    return _print_outcome(results, license_counts, gplv3_issues, enterprise_issues, output_dir)


def _yes_no(value):
    """'Yes', 'No' o 'Unknown' per un valore di compatibilita'."""
    if value:
        return 'Yes'
    return 'No' if value is False else 'Unknown'


def generate_csv_report(artifacts, output_dir):
    """Genera un report CSV con la mappatura artifact → licenza"""
    csv_path = output_dir / 'license-artifacts-mapping.csv'
    with open(csv_path, 'w', newline='', encoding='utf-8') as csvfile:
        fieldnames = ['GroupId', 'ArtifactId', 'Version', 'License', 'License Category', 'GPLv3 Compatible', 'Enterprise Safe', 'Exception', 'Exception Reason']
        writer = csv.DictWriter(csvfile, fieldnames=fieldnames)
        writer.writeheader()
        for artifact in artifacts:
            writer.writerow({
                'GroupId': artifact['groupId'],
                'ArtifactId': artifact['artifactId'],
                'Version': artifact['version'],
                'License': artifact['license'],
                'License Category': artifact['license_category'],
                'GPLv3 Compatible': _yes_no(artifact['gplv3_compatible']),
                'Enterprise Safe': _yes_no(artifact['enterprise_safe']),
                'Exception': 'Yes' if artifact.get('has_exception', False) else '',
                'Exception Reason': artifact.get('exception_reason', '') or ''
            })


def _html_head(data):
    """Intestazione della pagina: stili, script e riepilogo."""
    return f"""<!DOCTYPE html>
<html>
<head>
    <title>License Analysis Report</title>
    <style>
        body {{ font-family: 'Segoe UI', Arial, sans-serif; margin: 20px; background: #f5f5f5; }}
        .container {{ max-width: 1600px; margin: 0 auto; background: white; padding: 20px; border-radius: 8px; box-shadow: 0 2px 4px rgba(0,0,0,0.1); }}
        h1 {{ color: #333; border-bottom: 3px solid #007bff; padding-bottom: 10px; }}
        .summary {{ background: #e8f4ff; padding: 15px; border-radius: 5px; margin-bottom: 20px; border-left: 4px solid #007bff; }}
        .summary-grid {{ display: grid; grid-template-columns: repeat(auto-fit, minmax(200px, 1fr)); gap: 15px; margin-top: 10px; }}
        .summary-card {{ background: white; padding: 10px; border-radius: 4px; text-align: center; }}
        .summary-card .number {{ font-size: 2em; font-weight: bold; color: #007bff; }}
        .summary-card .label {{ color: #666; font-size: 0.9em; }}
        .issues {{ background: #fff3cd; border-left: 4px solid #ffc107; padding: 15px; margin: 20px 0; border-radius: 5px; }}
        .issues h3 {{ margin-top: 0; color: #856404; }}
        .issues ul {{ margin: 10px 0; }}
        table {{ border-collapse: collapse; width: 100%; margin-top: 10px; table-layout: fixed; }}
        th, td {{ border: 1px solid #ddd; padding: 10px; text-align: left; }}
        th {{ background-color: #007bff; color: white; position: sticky; top: 0; z-index: 10; }}
        tr:nth-child(even) {{ background-color: #f9f9f9; }}
        tr:hover {{ background-color: #f0f8ff; }}
        .compatible {{ color: #28a745; font-weight: bold; }}
        .incompatible {{ color: #dc3545; font-weight: bold; }}
        .unknown {{ color: #ffc107; font-weight: bold; }}
        .group-header {{ background: #f8f9fa; font-weight: bold; border-left: 3px solid #007bff; }}

        /* License cell styling */
        .license-cell {{
            max-width: 500px;
            position: relative;
            cursor: pointer;
            word-break: break-word;
        }}
        .license-text {{
            display: block;
            max-height: 3em;
            overflow: hidden;
            transition: max-height 0.3s ease;
        }}
        .license-cell:hover .license-text,
        .license-cell.expanded .license-text {{
            max-height: none;
            background: #fffbf0;
            padding: 5px;
            border-radius: 3px;
            box-shadow: 0 2px 4px rgba(0,0,0,0.1);
            position: relative;
            z-index: 5;
        }}
        .copy-button {{
            display: none;
            position: absolute;
            right: 5px;
            top: 5px;
            padding: 3px 8px;
            background: #007bff;
            color: white;
            border: none;
            border-radius: 3px;
            cursor: pointer;
            font-size: 12px;
            z-index: 10;
        }}
        .license-cell:hover .copy-button,
        .license-cell.expanded .copy-button {{
            display: inline-block;
        }}
        .copy-button:hover {{
            background: #0056b3;
        }}
        .expand-hint {{
            font-size: 11px;
            color: #666;
            font-style: italic;
            display: inline;
            margin-left: 5px;
        }}

        /* Exception cell styling */
        .exception-cell {{
            max-width: 300px;
            position: relative;
            cursor: pointer;
            word-break: break-word;
        }}
        .exception-text {{
            display: block;
            max-height: 3em;
            overflow: hidden;
            transition: max-height 0.3s ease;
        }}
        .exception-cell:hover .exception-text,
        .exception-cell.expanded .exception-text {{
            max-height: none;
            background: #fff9e6;
            padding: 5px;
            border-radius: 3px;
            box-shadow: 0 2px 4px rgba(0,0,0,0.1);
            position: relative;
            z-index: 5;
        }}
        .exception-copy-button {{
            display: none;
            position: absolute;
            right: 5px;
            top: 5px;
            padding: 3px 8px;
            background: #856404;
            color: white;
            border: none;
            border-radius: 3px;
            cursor: pointer;
            font-size: 12px;
            z-index: 10;
        }}
        .exception-cell:hover .exception-copy-button,
        .exception-cell.expanded .exception-copy-button {{
            display: inline-block;
        }}
        .exception-copy-button:hover {{
            background: #6c5229;
        }}

        /* Column widths */
        th:nth-child(1), td:nth-child(1) {{ width: 18%; }}
        th:nth-child(2), td:nth-child(2) {{ width: 18%; }}
        th:nth-child(3), td:nth-child(3) {{ width: 8%; }}
        th:nth-child(4), td:nth-child(4) {{ width: 30%; }}
        th:nth-child(5), td:nth-child(5) {{ width: 6%; }}
        th:nth-child(6), td:nth-child(6) {{ width: 6%; }}
        th:nth-child(7), td:nth-child(7) {{ width: 14%; }}

        /* Exception styling */
        .exception-badge {{
            background: #fff3cd;
            color: #856404;
            padding: 2px 6px;
            border-radius: 3px;
            font-size: 11px;
            font-weight: bold;
            display: inline-block;
            margin-top: 3px;
        }}
        tr.has-exception {{
            background-color: #fff9e6 !important;
        }}
        tr.has-exception:hover {{
            background-color: #fff3cd !important;
        }}
    </style>
    <script>
        function copyToClipboard(text) {{
            navigator.clipboard.writeText(text).then(function() {{
                // Show temporary success message
                event.target.textContent = 'Copied!';
                setTimeout(function() {{
                    event.target.textContent = 'Copy';
                }}, 1500);
            }});
        }}

        function toggleExpand(element) {{
            element.classList.toggle('expanded');
        }}

        document.addEventListener('DOMContentLoaded', function() {{
            // Add click handlers to license cells
            document.querySelectorAll('.license-cell').forEach(function(cell) {{
                cell.addEventListener('click', function(e) {{
                    if (!e.target.classList.contains('copy-button')) {{
                        toggleExpand(this);
                    }}
                }});
            }});

            // Add click handlers to exception cells
            document.querySelectorAll('.exception-cell').forEach(function(cell) {{
                cell.addEventListener('click', function(e) {{
                    if (!e.target.classList.contains('exception-copy-button')) {{
                        toggleExpand(this);
                    }}
                }});
            }});
        }});
    </script>
</head>
<body>
    <div class="container">
        <h1>Third-party License Analysis Report</h1>
        <div class="summary">
            <h2>Summary</h2>
            <div class="summary-grid">
                <div class="summary-card">
                    <div class="number">{data['summary']['total_artifacts']}</div>
                    <div class="label">Total Artifacts</div>
                </div>
                <div class="summary-card">
                    <div class="number">{len(data['summary']['license_counts'])}</div>
                    <div class="label">License Types</div>
                </div>
                <div class="summary-card">
                    <div class="number">{len(data['summary']['compatibility_issues'])}</div>
                    <div class="label">Issues</div>
                </div>
            </div>
        </div>
"""


def _html_issues(issues):
    """Riquadro dei problemi di compatibilita', vuoto se non ce ne sono."""
    if not issues:
        return ''
    html = """
        <div class="issues">
            <h3>⚠️ Compatibility Issues</h3>
            <ul>
"""
    for issue in issues:
        html += f"                <li>{html_module.escape(issue)}</li>\n"
    html += """            </ul>
        </div>
"""
    return html


def _css_class(value):
    if value:
        return 'compatible'
    return 'incompatible' if value is False else 'unknown'


def _icon(value):
    if value:
        return "✅"
    return "❌" if value is False else "❓"


def _js_string(text):
    return text.replace("'", "\\'")


def _html_exception_cell(artifact):
    """Cella dell'eccezione gestita, vuota se l'artifact non ne ha."""
    if not artifact.get('has_exception', False):
        return ''
    escaped_reason = html_module.escape(artifact.get('exception_reason', ''))
    return f'''<div class="exception-cell">
                    <span class="exception-badge">EXCEPTION</span><br>
                    <span class="exception-text">{escaped_reason}</span>
                    <button class="exception-copy-button" onclick="copyToClipboard('{_js_string(escaped_reason)}')">Copy</button>
                </div>'''


def _html_row(artifact):
    """Riga della tabella per un artifact."""
    row_class = 'has-exception' if artifact.get('has_exception', False) else ''
    escaped_license = html_module.escape(artifact['license'])
    return f"""<tr class="{row_class}">
                <td>{html_module.escape(artifact['groupId'])}</td>
                <td><strong>{html_module.escape(artifact['artifactId'])}</strong></td>
                <td>{html_module.escape(artifact['version'])}</td>
                <td class="license-cell">
                    <span class="license-text">{escaped_license}</span>
                    <button class="copy-button" onclick="copyToClipboard('{_js_string(escaped_license)}')">Copy</button>
                </td>
                <td class="{_css_class(artifact['gplv3_compatible'])}">{_icon(artifact['gplv3_compatible'])}</td>
                <td class="{_css_class(artifact['enterprise_safe'])}">{_icon(artifact['enterprise_safe'])}</td>
                <td>{_html_exception_cell(artifact)}</td>
            </tr>"""


def generate_html_report(data, output_dir):
    """Genera report HTML migliorato"""
    artifacts_by_group = defaultdict(list)
    for artifact in data['artifacts']:
        artifacts_by_group[artifact['groupId']].append(artifact)

    html = _html_head(data)
    html += _html_issues(data['summary']['compatibility_issues'])

    html += """
        <h2>Complete Artifact Listing</h2>
        <p style="font-size: 14px; color: #666; margin-bottom: 10px;">
            💡 Hover over license or exception cells to view full text. Use Copy button to copy the content.<br>
            ⚠️ Artifacts with yellow background have managed exceptions.
        </p>
        <table>
            <tr><th>Group ID</th><th>Artifact ID</th><th>Version</th><th>License</th><th>GPLv3</th><th>Enterprise</th><th>Exception</th></tr>
"""

    for group_id in sorted(artifacts_by_group.keys()):
        artifacts = sorted(artifacts_by_group[group_id], key=lambda x: x['artifactId'])
        html += f'<tr class="group-header"><td colspan="7">{html_module.escape(group_id)} ({len(artifacts)} artifacts)</td></tr>'
        for artifact in artifacts:
            html += _html_row(artifact)

    html += """        </table>
    </div>
</body>
</html>"""

    with open(output_dir / 'license-compatibility-report.html', 'w', encoding='utf-8') as f:
        f.write(html)


def _md_distribution(data):
    md = "## 📈 License Distribution\n\n"
    md += "| License Type | Count | Percentage |\n"
    md += "|-------------|-------|------------|\n"
    total = data['summary']['total_artifacts']
    for license_type, count in sorted(data['summary']['license_counts'].items(), key=lambda x: x[1], reverse=True):
        percentage = (count / total * 100) if total > 0 else 0
        md += f"| {license_type} | {count} | {percentage:.1f}% |\n"
    return md


def _md_issues(issues):
    md = "\n## ⚠️ Compatibility Issues\n"
    if not issues:
        return md + "✅ No compatibility issues detected\n"
    for issue in issues:
        md += f"- ❌ {issue}\n"
    return md


def _md_exceptions(exceptions):
    if not exceptions:
        return ''
    md = "\n## 🔶 Managed Exceptions\n\n"
    md += "The following artifacts have known compatibility issues but are managed through exceptions:\n\n"
    for artifact in exceptions:
        md += f"- **{artifact['groupId']}:{artifact['artifactId']}** ({artifact['license_category']})\n"
        md += f"  - Reason: {artifact['exception_reason']}\n"
    return md


def _md_by_license(artifacts_by_license):
    md = "\n## 📋 Artifacts by License Type\n\n"
    for license_type, artifacts in sorted(artifacts_by_license.items()):
        md += f"\n### {license_type} ({len(artifacts)} artifacts)\n"
        for artifact in artifacts[:5]:
            md += f"- {artifact}\n"
        if len(artifacts) > 5:
            md += f"- ... and {len(artifacts) - 5} more\n"
    return md


def _md_analysis(artifacts):
    compatible_both = sum(1 for a in artifacts if a['gplv3_compatible'] and a['enterprise_safe'])
    rows = [
        ("⚠️ GPLv3 issue only", "No", "Yes", sum(1 for a in artifacts if not a['gplv3_compatible'] and a['enterprise_safe'])),
        ("⚠️ Enterprise issue only", "Yes", "No", sum(1 for a in artifacts if a['gplv3_compatible'] and not a['enterprise_safe'])),
        ("❌ Both issues", "No", "No", sum(1 for a in artifacts if a['gplv3_compatible'] is False and a['enterprise_safe'] is False)),
        ("❓ Unknown", "Unknown", "Unknown", sum(1 for a in artifacts if a['gplv3_compatible'] is None or a['enterprise_safe'] is None)),
    ]
    md = "\n## 🔍 Compatibility Analysis\n\n"
    md += "| Status | GPLv3 Compatible | Enterprise Safe | Count |\n"
    md += "|--------|------------------|-----------------|-------|\n"
    md += f"| ✅ Compatible with both | Yes | Yes | {compatible_both} |\n"
    for status, gplv3, enterprise, count in rows:
        if count > 0:
            md += f"| {status} | {gplv3} | {enterprise} | {count} |\n"
    return md


def generate_markdown_report(data, output_dir):
    """Genera report Markdown migliorato"""
    exceptions = [a for a in data['artifacts'] if a.get('has_exception', False)]

    md = "# 📄 License Compatibility Report\n\n"
    md += "## 📊 Summary\n"
    md += f"- **Total Artifacts:** {data['summary']['total_artifacts']}\n"
    md += f"- **License Types:** {len(data['summary']['license_counts'])}\n"
    md += f"- **Compatibility Issues:** {len(data['summary']['compatibility_issues'])}\n"
    md += f"- **Managed Exceptions:** {len(exceptions)}\n\n"
    md += _md_distribution(data)
    md += _md_issues(data['summary']['compatibility_issues'])
    md += _md_exceptions(exceptions)
    md += _md_by_license(data['summary']['artifacts_by_license'])
    md += _md_analysis(data['artifacts'])
    md += f"\n---\n*Report generated for {data['summary']['total_artifacts']} dependencies*\n"

    with open(output_dir / 'license-compatibility-report.md', 'w', encoding='utf-8') as f:
        f.write(md)


if __name__ == '__main__':
    import argparse
    parser = argparse.ArgumentParser(description='Analizza le licenze delle dipendenze Maven')
    parser.add_argument('--exceptions', help='File JSON con le eccezioni di licenza', default='license-exceptions.json')
    args = parser.parse_args()

    exit_code = analyze_licenses(exceptions_file=args.exceptions)
    sys.exit(exit_code if exit_code else 0)
