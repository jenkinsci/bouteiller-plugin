# REST API

The API that the app uses.

Standard Jenkins authentication (user name and API token), prefix `/bouteiller/api/v1`.

| Method | Path | Purpose |
|---|---|---|
| `GET` | `/info` | Plugin version, API version and features |
| `PUT` | `/registrations/{id}` | Create or update the registration of a device of the current user |
| `GET` | `/registrations/{id}` | State of the registration (`active`, `expired`) |
| `DELETE` | `/registrations/{id}` | Unregister |
| `GET` / `PUT` | `/registrations/{id}/subscriptions` | Read / replace the subscriptions |
| `POST` | `/registrations/{id}/test` | Send a test notification now |
| `GET` | `/job/{path}/{n}/stages` | Stages and parallel branches of a Pipeline build, with status, timing and agent |
| `GET` | `/job/{path}/{n}/inputs` | Pending inputs of a Pipeline build, with their parameters |
| `GET` | `/job/{path}/{n}/sonar` | SonarQube analyses of a build: server, project key, branch or pull request, task |
| `GET` | `/sonar/analyses` | Last analysis of each SonarQube project of each job the user can read |
| `GET` | `/dependency-track/uploads` | Last upload of each Dependency-Track project of each job the user can read: API and interface addresses, UUID, name and version of the project, mode, build |

`{path}` is the path of the job as in the URLs of Jenkins (`job/folder/job/name`).
