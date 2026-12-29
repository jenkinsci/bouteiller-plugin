# Detection of the SonarQube analyses and Dependency-Track uploads

Both can be turned off in *Manage Jenkins › System › Bouteiller*.

## SonarQube analyses

Every SonarQube scanner ends an analysis with two lines, whatever its prefix:

```
ANALYSIS SUCCESSFUL, you can find the results at: https://sonar.example.com/dashboard?id=com.example:app
More about the report processing at https://sonar.example.com/api/ce/task?id=AXyz
```

The logs of freestyle, Maven and multi-configuration builds are read as they are written, on the controller, with a
substring search per line; the log itself is left unchanged. Pipeline builds are read when they complete, from the
last 64 KB of the log of each step (a scanner prints both lines at the end of its step). The analyses are kept with
the build, and the last analysis of each project of each job in
`JENKINS_HOME/io.jenkins.plugins.bouteiller.sonar.SonarIndex.xml`, which follows the renaming and deletion of jobs.

## Dependency-Track uploads

When a build of any kind completes, the plugin reads what the `dependencyTrackPublisher` step of the Dependency-Track
plugin left:

- in **synchronous** mode, its action on the build: UUID, name and version of the project;
- in both modes, the last 512 KB of the log, in English or German, for the address of the API and, in **asynchronous**
  mode, the UUID of the project when the job designates it by UUID:

```
[DependencyTrack] Publishing artifact "bom.json" to Dependency-Track - https://dtrack-api.example.com
[DependencyTrack] The artifact was successfully published. You may now navigate to https://dtrack.example.com/projects/1f2… to view the results.
```

An asynchronous upload to a project designated by name and version tells nothing about the project: the app links
such a job by hand. The last upload of each project of each job is kept in
`JENKINS_HOME/io.jenkins.plugins.bouteiller.dependencytrack.DependencyTrackIndex.xml`, which follows the renaming and
deletion of jobs.
