"""Kills the running app again and again while it works, then checks that no task was lost or repeated.

Uses its own temporary database and the fake AI. From the project folder, with the database running
and port 8080 free:

    (cd backend && ./mvnw package)
    python3 scripts/crash_test.py
"""
import http.cookiejar
import json
import os
import random
import signal
import subprocess
import tempfile
import time
import urllib.error
import urllib.request

JOBS = 30
MAX_KILLS = 12
BASE = 'http://localhost:8080'
os.chdir(os.path.join(os.path.dirname(os.path.abspath(__file__)), '..'))


def sql(query, db='crash_test'):
    command = ['docker', 'compose', 'exec', '-T', 'postgres', 'psql', '-U', 'interview_prep', '-d', db,
               '-v', 'ON_ERROR_STOP=1', '-tAc', query]
    return subprocess.run(command, capture_output=True, text=True, check=True).stdout.strip()


def start_app(log):
    env = dict(os.environ, DB_NAME='crash_test', AI_PROVIDER='fake', AI_FAKE_DELAY='400ms', AI_TIMEOUT='1s',
               WORKER_LOCK_DURATION='2s', JOBS_PER_DAY='1000')
    app = subprocess.Popen(['java', '-jar', 'target/backend-0.0.1-SNAPSHOT.jar'], cwd='backend', env=env,
                           stdout=log, stderr=log)
    for _ in range(300):
        if app.poll() is not None:
            raise SystemExit('The app stopped while starting. Is port 8080 already in use?')
        try:
            urllib.request.urlopen(BASE + '/api/me', timeout=1)
        except urllib.error.HTTPError:
            return app  # Any answer, even 401, means it's up.
        except OSError:
            time.sleep(0.1)
    app.kill()
    raise SystemExit("The app didn't start in time.")


def save_jobs():
    cookies = http.cookiejar.CookieJar()
    web = urllib.request.build_opener(urllib.request.HTTPCookieProcessor(cookies))
    try:
        web.open(BASE + '/api/me')  # Sets the CSRF cookie.
    except urllib.error.HTTPError:
        pass

    def post(path, body):
        token = next(c.value for c in cookies if c.name == 'XSRF-TOKEN')
        headers = {'Content-Type': 'application/json', 'X-XSRF-TOKEN': token}
        web.open(urllib.request.Request(BASE + path, json.dumps(body).encode(), headers)).read()

    post('/api/auth/signup', {'email': 'crash@test.example', 'password': 'correct horse'})
    for number in range(JOBS):
        post('/api/jobs', {'title': f'Job {number}', 'company': 'Acme',
                           'description': 'Java\nNice to have: Docker\nPostgres and PostgreSQL'})


def unfinished():
    return int(sql("SELECT count(*) FROM tasks WHERE status IN ('PENDING', 'RUNNING')"))


sql('DROP DATABASE IF EXISTS crash_test', 'interview_prep')
sql('CREATE DATABASE crash_test', 'interview_prep')
log = tempfile.NamedTemporaryFile('w', prefix='crash-test-', suffix='.log', delete=False)
print('App log:', log.name)
app = None
try:
    app = start_app(log)
    save_jobs()
    kills = mid_task = 0
    while kills < MAX_KILLS and unfinished():
        time.sleep(random.uniform(0.6, 1.8))
        app.send_signal(signal.SIGKILL)  # No chance to clean up, like a power cut.
        app.wait()
        kills += 1
        mid_task += sql("SELECT count(*) FROM tasks WHERE status = 'RUNNING' AND locked_until > now()") != '0'
        app = start_app(log)
    deadline = time.time() + 60
    while unfinished() and time.time() < deadline:
        time.sleep(0.5)

    correct = int(sql("""
        SELECT count(*) FROM (
            SELECT js.job_id FROM job_skills js JOIN skills s ON s.id = js.skill_id
            GROUP BY js.job_id
            HAVING string_agg(s.canonical_name, ',' ORDER BY s.canonical_name) = 'Docker,Java,PostgreSQL'
        ) AS complete_jobs"""))
    tasks = int(sql('SELECT count(*) FROM tasks'))
    print(f'Kills: {kills}, of which {mid_task} hit a running task')
    print(f'Tasks that had to run again: {sql("SELECT count(*) FROM tasks WHERE attempts > 1")}')
    print(f'Jobs with exactly the right skills: {correct} of {JOBS}')
    print(f'Tasks: {tasks} for {JOBS} jobs, {unfinished()} unfinished')
    passed = correct == JOBS and tasks == JOBS and unfinished() == 0
    print('PASSED' if passed else 'FAILED')
finally:
    if app:
        app.kill()
        app.wait()
    sql('DROP DATABASE crash_test WITH (FORCE)', 'interview_prep')
raise SystemExit(0 if passed else 1)
