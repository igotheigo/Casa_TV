import http.server,json,urllib.parse,os
class S(http.server.SimpleHTTPRequestHandler):
    def __init__(s,*a): super().__init__(*a,directory='/tmp/srv')
    def do_GET(s):
        u=urllib.parse.urlparse(s.path); q=urllib.parse.parse_qs(u.query)
        open('/tmp/srv/pedidos.log','a').write(s.path+'\n')
        if u.path=='/clima': o={"latitude":-3.75,"longitude":-38.5,"current_units":{"temperature_2m":"C"},"current":{"time":"2026-12-25T09:00","interval":900,"temperature_2m":29.4,"weather_code":int(os.environ.get('CEU','2')),"is_day":1}}
        elif u.path=='/lugares': o={"results":[{"id":1,"name":"Fortaleza","latitude":-3.71722,"longitude":-38.54306,"country_code":"BR","country":"Brasil","admin1":"Ceará"},{"id":2,"name":"Fortaleza","latitude":-4.18,"longitude":-77.7,"country_code":"PE","country":"Peru","admin1":"Amazonas"}]} if 'fort' in q['name'][0].lower() else {"generationtime_ms":.1}
        else: return super().do_GET()
        b=json.dumps(o).encode(); s.send_response(200); s.send_header('Content-Type','application/json'); s.send_header('Content-Length',str(len(b))); s.end_headers(); s.wfile.write(b)
    def log_message(s,*a): pass
http.server.ThreadingHTTPServer(('127.0.0.1',9000),S).serve_forever()
