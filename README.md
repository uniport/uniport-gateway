# Uniport-Gateway

[![Main build](https://github.com/uniport/uniport-gateway/actions/workflows/main.yaml/badge.svg)](https://github.com/uniport/uniport-gateway/actions/workflows/main.yaml)

The Uniport-Gateway acts as a reverse proxy for all requests in Uniport.

## Why yet another reverse proxy?

There are some unique requirements that could not be fulfilled by an existing implementation including, but not limited to:

* Relying party as a reverse proxy with routing
* Handling parallel authentication requests
* Session bag - only the session cookie leaves the platform
* HA deployment on Kubernetes
* Maximum flexibility with minimal components

Regarding the architecture it is heavily inspired by [traefik](https://github.com/traefik/traefik).

## Overview

The Uniport-Gateway build on top of the concepts of `entrypoints`, `routers`, `middlewares`, `services` and `providers`:

* An `entrypoint` configures the port it is listening on
* A `router` configures a `rule` to route requests, e.g. based on the request's host or path
* A `router` may have `middlewares` to manipulate a request
* A `router` passes the request to a `service` that forward the request to the destination server
* A `provider` reads configuration, e.g. from a file, and provisions the `router`, `middlewares` and `services` accordingly.

![Concept](./docs/src/main/mkdocs/content/01-introduction/data/Concept.drawio.png)

## Configuration

The Uniport-Gateway has two different types of configuration, a `static` configuration and `dynamic` configurations:

* The `static` configuration is the minimal configuration needed to start the Uniport-Gateway and cannot be changed at runtime. It consists of `entrypoints` and `providers`.
* The `dynamic` configuration configures `routers`, `middlewares` and `services`. It can be dynamically updated and applied at runtime.

The simplest `provider` is the `file` provider. It reads the configuration from a JSON file and searches at the following locations:

1. File pointed at by the environment variable `UNIPORT_GATEWAY_JSON`
2. File pointed at by the system property `UNIPORT_GATEWAY_JSON`
3. File `uniport-gateway.json` in the `/etc/uniport-gateway/default/` directory
4. File `uniport-gateway.json` in the current working directory

## Build

```bash
mvn clean install
```

**Note**: Your configuration at [~/.m2/settings.xml](http://maven.apache.org/settings.html#Servers) needs to exist with the following content:

```xml
<servers>
    <server>
        <id>inventage-portal-group</id>
        <username>username</username>
        <password>password</password>
    </server>
</servers>
```

(It is also possible to use [user tokens](https://help.sonatype.com/repomanager3/system-configuration/user-authentication/security-setup-with-user-tokens), instead of username/password)

If you do not have a login, then it is also possible to build with the following command (by disabling the download of private dependencies; *this does not build the helm chart*):

```bash
mvn clean install -pl '!helm' -Dpublic=true
```

Alternatively, the **latest releases** are available on the GitHub Container Registry: <https://github.com/uniport/uniport-gateway/pkgs/container/uniport-gateway>

### Dependency updates

To check for newer dependency and plugin versions and get a [libyear](https://libyear.com/) report, run:

```bash
mvn -Pdependency-updates validate
```

Normal builds skip this check because it queries Maven Central once per dependency, which takes a while.

To apply updates automatically: `mvn versions:update-properties versions:use-latest-versions -N`

### Helm module

The Helm chart is the part of the build that needs private access, so without a login just leave the module out as shown above. Building it requires a `helm` binary on the `PATH` and a one-time registry login:

```shell
helm registry login uniportcr.artifacts.inventage.com --username ...
```

The version of the `portal-lib` chart dependency is defined in [`helm/src/main/resources/Chart.yaml`](helm/src/main/resources/Chart.yaml) (single source of truth, pinned via the committed `Chart.lock`). The first build downloads the chart tarball into `helm/src/main/resources/charts/` (gitignored); every subsequent build reuses it from there, including after `mvn clean`.

To bump the chart library version:

1. Adjust the version in `helm/src/main/resources/Chart.yaml`
2. Run `helm dependency update helm/src/main/resources` from the project root (downloads the new tarball and updates `Chart.lock`)
3. Commit `Chart.yaml` and `Chart.lock` together

## Supply Chain

Builds of `main` and `X.Y.x` maintenance branches generate a CycloneDX SBOM of the Docker image, attest it (together with SLSA provenance) to the image via [cosign](https://github.com/sigstore/cosign), and upload it to the Inventage-internal Dependency-Track instance. This is handled by the shared [`shared-sbom.yml`](https://github.com/uniport/workflows/blob/main/.github/workflows/shared-sbom.yml) workflow in `uniport/workflows`; see the [workflows README](https://github.com/uniport/workflows/blob/main/README.md#sbom-attestation--dependency-track) for design and verification details.

Released images published to the GitHub Container Registry carry their attestations. Verify one and extract its SBOM with the public key [`cosign.pub`](https://github.com/uniport/workflows/blob/main/cosign.pub):

```sh
cosign verify-attestation --key cosign.pub --type cyclonedx --insecure-ignore-tlog \
  ghcr.io/uniport/uniport-gateway@sha256:<digest>
```

## Launch

### IDE

A simple setup can be launched by first starting some background services with [docker compose](server/src/test/resources/configs/router-rules/docker-compose.yml), and then run the Uniport-Gateway with the launch config `Launch (router-rules)` (VSCode) or the run config `UniportGateway` (IntelliJ).

```bash
docker compose -f server/src/test/resources/configs/router-rules/docker-compose.yml up
```

Then visit <http://localhost:20000>

> **Note**: To use the run config in IntelliJ, the plugin `net.ashald.envfile` has to be installed.

### Docker

Alternatively, a similar configuration can be launched by running [docker compose](starter-kit/docker-compose.yml).

```bash
docker compose -f starter-kit/docker-compose.yml up
```

Then visit <http://localhost:20000>

> **Important**: For the service discovery of the `docker` provider to work, the `/var/run/docker.sock` has to be available and have permissions set to `666`. There are [some security aspects](https://cheatsheetseries.owasp.org/cheatsheets/Docker_Security_Cheat_Sheet.html#rule-1-do-not-expose-the-docker-daemon-socket-even-to-the-containers) involved.
