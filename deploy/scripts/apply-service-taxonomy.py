#!/usr/bin/env python3
"""Apply the approved two-level taxonomy through audited admin APIs.

Reads a short-lived administrator access token from stdin. Dry-run by default;
--apply requires a new --snapshot directory, written before the first mutation.
Never writes credentials. Re-running after a partial failure safely resumes.
"""
import argparse
import copy
import json
from pathlib import Path
import sys
from urllib.error import HTTPError
from urllib.request import Request, build_opener, ProxyHandler


def apply_taxonomy(base_url, token, spec, snapshot, apply=False):
    opener = build_opener(ProxyHandler({}))
    mutations = []
    token = token[7:] if token.startswith('Bearer ') else token

    def api(path, body=None, method=None):
        request = Request(base_url.rstrip('/') + path,
                          data=None if body is None else json.dumps(body, ensure_ascii=False).encode('utf-8'),
                          headers={'Authorization': 'Bearer ' + token,
                                   'Content-Type': 'application/json'}, method=method)
        try:
            with opener.open(request, timeout=30) as response:
                result = json.loads(response.read().decode('utf-8'))
        except HTTPError as error:
            raise RuntimeError('{} {} failed: {}'.format(request.get_method(), path, error.read().decode('utf-8'))) from None
        if body is not None:
            mutations.append({'method': request.get_method(), 'path': path, 'id': result.get('id'), 'version': result.get('version')})
            write('progress.json', mutations)
        return result

    def write(name, value):
        if apply:
            (snapshot / name).write_text(json.dumps(value, ensure_ascii=False, indent=2), encoding='utf-8')

    categories_path = '/admin/content/categories'
    services_path = '/admin/site/home/services'
    categories = api(categories_path)
    services = api(services_path)
    by_name = {category['name']: category for category in categories}
    if len(by_name) != len(categories):
        raise RuntimeError('Duplicate category names; inspect before applying')
    groups = {group['id']: group for group in services['groups']}
    targets = {}
    plan = []
    for group in spec['groups']:
        current = groups.get(group['id'])
        if current is None:
            raise RuntimeError('Expected service group missing: ' + group['id'])
        parent = by_name.get(group['label'])
        if parent and parent.get('parentId') is not None:
            raise RuntimeError('Target parent name already belongs to a child: ' + group['label'])
        for value, label, aliases in group['items']:
            if len([item for item in current['options'] if item['id'] == value and item['value'] == value]) != 1:
                raise RuntimeError('Service item changed; inspect before applying: ' + value)
            matches = [by_name[name] for name in [label] + aliases if name in by_name]
            if len(matches) > 1:
                raise RuntimeError('Ambiguous existing categories for ' + label)
            targets[value] = matches[0] if matches else None
            if matches and matches[0].get('selectable') is False:
                raise RuntimeError('Cannot convert an existing parent to a child: ' + label)
            plan.append({'parent': group['label'], 'name': label, 'existingId': matches[0]['id'] if matches else None})
    if not apply:
        return {'apply': False, 'plan': plan}
    snapshot.mkdir(mode=0o700, parents=True, exist_ok=False)
    write('before.json', {'categories': categories, 'services': services})
    write('plan.json', plan)
    # Optimistic version checks on every update also protect against concurrent edits.
    if categories != api(categories_path) or services != api(services_path):
        raise RuntimeError('Configuration changed during planning; run again')

    # Detach only categories that need a new parent. Keep all published item IDs,
    # visibility, order and historical consultation values intact.
    moving_ids = set()
    for group in spec['groups']:
        parent = by_name.get(group['label'])
        for value, label, aliases in group['items']:
            existing = targets[value]
            if existing and (not parent or existing.get('parentId') != parent['id']):
                moving_ids.add(existing['id'])
    if moving_ids:
        detached = copy.deepcopy(services['groups'])
        live_ids = {category['id'] for category in categories}
        for group in detached:
            # V17 may retain references to subsequently deleted legacy categories.
            group['categoryIds'] = [id for id in group['categoryIds'] if id in live_ids and id not in moving_ids]
            for item in group['options']:
                if item.get('categoryId') in moving_ids:
                    item['categoryId'] = None
        if detached != services['groups']:
            services = api(services_path, {'version': services['version'], 'groups': detached}, 'PUT')

    def save(existing, name, parent_id, sort_order, description):
        payload = {'name': name, 'parentId': parent_id, 'sortOrder': sort_order, 'description': description}
        if existing:
            if all(existing.get(key) == value for key, value in payload.items()):
                return existing
            payload.update(version=existing['version'], status=existing['status'], moveToRoot=parent_id is None)
            return api(categories_path + '/' + str(existing['id']), payload, 'PUT')
        return api(categories_path, payload, 'POST')

    parent_ids, child_ids = {}, {}
    for group_index, group in enumerate(spec['groups']):
        parent = save(by_name.get(group['label']), group['label'], None, group_index * 10, group['description'])
        parent_ids[group['id']] = parent['id']
        for index, (value, label, aliases) in enumerate(group['items']):
            child = save(targets[value], label, parent['id'], index * 10, None)
            child_ids[value] = child['id']

    final_groups = copy.deepcopy(services['groups'])
    for definition in spec['groups']:
        group = next(group for group in final_groups if group['id'] == definition['id'])
        group.update(label=definition['label'], description=definition['description'], categoryIds=[parent_ids[group['id']]])
        for value, label, aliases in definition['items']:
            item = next(item for item in group['options'] if item['id'] == value)
            item.update(label=label, categoryId=child_ids[value])
    if final_groups != services['groups']:
        services = api(services_path, {'version': services['version'], 'groups': final_groups}, 'PUT')
    after = {'categories': api(categories_path), 'services': api(services_path)}
    for group in spec['groups']:
        for value, label, aliases in group['items']:
            category = next(category for category in after['categories'] if category['id'] == child_ids[value])
            assert category['name'] == label and category['parentId'] == parent_ids[group['id']]
    write('after.json', after)
    return {'apply': True, 'parents': parent_ids, 'children': child_ids, 'mutations': len(mutations), 'snapshot': str(snapshot)}


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--base-url', default='http://127.0.0.1:8080/api')
    parser.add_argument('--spec', type=Path, default=Path(__file__).resolve().parents[1] / 'content/service-taxonomy.json')
    parser.add_argument('--apply', action='store_true')
    parser.add_argument('--snapshot', type=Path)
    args = parser.parse_args()
    if args.apply and args.snapshot is None:
        parser.error('--apply requires --snapshot')
    token = sys.stdin.read().strip()
    if not token:
        parser.error('A short-lived administrator access token is required on stdin')
    print(json.dumps(apply_taxonomy(args.base_url, token, json.loads(args.spec.read_text(encoding='utf-8')), args.snapshot, args.apply), ensure_ascii=False))
