"""Запустити після server.py. Контрольний запис видаляється наприкінці."""
import json
from urllib.request import Request, urlopen
from urllib.error import HTTPError


def call(route="readings", token="", data=None, method=None, expected=200):
    req = Request("http://127.0.0.1:8765/" + route,
                  data=json.dumps(data).encode() if data is not None else None,
                  headers={"Authorization": "Bearer " + token, "Content-Type": "application/json"},
                  method=method)
    try:
        with urlopen(req, timeout=3) as response:
            assert response.status == expected
            return json.load(response)
    except HTTPError as err:
        assert err.code == expected, err


call(expected=401)
call("login", data=dict(login="guest", password="wrong"), expected=401)
guest, operator = [call("login", data=dict(login=name, password="geo123"))["token"]
                   for name in ("guest", "operator")]
sample = dict(id=0, well="test", temp=170)
call(token=guest, data=sample, expected=403)
call(token=operator, data=dict(sample, temp=-1), expected=400)
original = call(token=guest)
new = call(token=operator, data=sample)[-1]
assert new["well"] == "test"
assert call(token=operator, data=dict(new, temp=175))[-1]["temp"] == 175
assert call(token=operator, data=new, method="DELETE") == original
call(token=operator, data=new, method="DELETE", expected=404)
print("OK: CRUD, 400, 401, 403, 404")
