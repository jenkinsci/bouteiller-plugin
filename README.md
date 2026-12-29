# Bouteiller plugin

Jenkins plugin of [Bouteiller](https://bouteiller.mannocci.fr), the Jenkins client for iPhone and iPad
([App Store](https://apps.apple.com/app/id6828097946?ppid=386edd53-2e0e-4db6-808b-ec8c397e36bf)). Optional: the app
works without it. It brings:

- **Push notifications**: build started, succeeded, failed (with the failed stage of a Pipeline), unstable, fixed,
  aborted, and input pending, sent within seconds even when the device cannot reach Jenkins (no VPN needed on the
  phone).
- **A stable API** for the stages and pending inputs of Pipeline builds, computed from the flow graph: the same
  whatever display plugins (Stage View, Graph View) are installed.
- **SonarQube analyses of the builds**, found in their logs, so that the app links each job to its SonarQube projects
  whatever the way the analysis is run (Maven `sonar:sonar`, Gradle, SonarScanner CLI…), with or without the SonarQube
  Scanner plugin. The plugin never contacts SonarQube and holds no SonarQube credentials.
- **Dependency-Track uploads of the builds**, so that the app links each job to the Dependency-Track project it sends
  its BOM to. The Dependency-Track plugin does not export them in the API of the builds. The plugin never contacts
  Dependency-Track and holds no Dependency-Track key.

No required plugin dependency: the Pipeline features need `workflow-job` (and `pipeline-input-step` for inputs), the
Dependency-Track uploads need `dependency-track` (3.0 or later), and they are off without them.

## How push works

Each device registers with the plugin, using the credentials of its Jenkins user: APNs device token, an AES-256 key
generated on the device, and an access token issued by the relay. For each event, the plugin encrypts the event with
the key of each subscribed device (AES-GCM) and posts it to the **APNs signing relay** of the app, which signs the
request with the APNs key of the app and forwards it to Apple. The relay sees device tokens and encrypted content
only; the notification service extension of the app decrypts the event on the device.

The plugin never holds an APNs key: it cannot send anything to a device that did not register with it, and the relay
access token only lets it notify that device.

## Configuration

*Manage Jenkins › System › Bouteiller*: turn push notifications on or off, the search of SonarQube analyses, and the
record of Dependency-Track uploads; under *Advanced*, the relay URL (default
`https://bouteiller-relay.mannocci.fr`), the use of the Jenkins HTTP proxy, and a *Test the relay* button.

*Manage Jenkins › Bouteiller devices*: registered devices per user, with revocation.

A user only receives events of jobs they can read. Registrations are stored in
`JENKINS_HOME/io.jenkins.plugins.bouteiller.RegistrationStore.xml`, tokens and keys encrypted with Jenkins secrets.

## More

- [How the SonarQube analyses and the Dependency-Track uploads are found](DETECTION.md)
- [REST API used by the app](API.md)

## Contributing

Issues and pull requests are welcome on GitHub. The iOS app and the relay are not open source; the API of the plugin
and the format of the events are part of this repository.

## License

MIT, see [LICENSE](LICENSE).
