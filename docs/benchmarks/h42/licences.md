# Licences des composants embarqués

Relevé de la version 0.9.0, écrit par `scripts/publication/inventory.mjs` le 2026-12-27 : ne pas le corriger à la main. Ce n'est pas un avis juridique. HEIMDALL est sous « tous droits réservés » (`LICENSE`) ; chaque composant garde sa propre licence.

- **Image** : `sha256:10895eee3fd54135fa18ca190f428b54c0b41ccb10b393d8cfaf6376ad5b3f7a`, linux/amd64, Ubuntu 26.04.1 LTS.
- **Composants** : 119 bibliothèques de la passerelle, 3 du client, 140 paquets du système et un environnement Java.
- **« Non déterminé »** : 18. La source ne nomme pas la licence sous une forme lisible par un programme ; le texte d'un paquet reste dans l'image, `/usr/share/doc/<paquet>/copyright`.

## Bibliothèques de la passerelle

Dans l'archive et dans l'image. Source : `quarkus-app-dependencies.txt` et le POM de chaque bibliothèque, ou celui de son parent.

| Bibliothèque | Version | Licence déclarée |
| --- | --- | --- |
| com.aayushatharva.brotli4j:brotli4j | 1.24.0 | Apache License 2.0 |
| com.aayushatharva.brotli4j:native-windows-x86_64 | 1.24.0 | Apache License 2.0 |
| com.aayushatharva.brotli4j:service | 1.24.0 | Apache License 2.0 |
| com.fasterxml.jackson.core:jackson-annotations | 2.21 | The Apache Software License, Version 2.0 |
| com.fasterxml.jackson.core:jackson-core | 2.21.8 | The Apache Software License, Version 2.0 |
| com.fasterxml.jackson.core:jackson-databind | 2.21.8 | The Apache Software License, Version 2.0 |
| com.fasterxml.jackson.dataformat:jackson-dataformat-yaml | 2.21.8 | The Apache Software License, Version 2.0 |
| com.fasterxml.jackson.datatype:jackson-datatype-jdk8 | 2.21.8 | The Apache Software License, Version 2.0 |
| com.fasterxml.jackson.datatype:jackson-datatype-jsr310 | 2.21.8 | The Apache Software License, Version 2.0 |
| com.fasterxml.jackson.module:jackson-module-parameter-names | 2.21.8 | The Apache Software License, Version 2.0 |
| io.netty:netty-buffer | 4.1.140.Final | Apache License, Version 2.0 |
| io.netty:netty-codec-dns | 4.1.140.Final | Apache License, Version 2.0 |
| io.netty:netty-codec-haproxy | 4.1.140.Final | Apache License, Version 2.0 |
| io.netty:netty-codec-http2 | 4.1.140.Final | Apache License, Version 2.0 |
| io.netty:netty-codec-http | 4.1.140.Final | Apache License, Version 2.0 |
| io.netty:netty-codec-socks | 4.1.140.Final | Apache License, Version 2.0 |
| io.netty:netty-codec | 4.1.140.Final | Apache License, Version 2.0 |
| io.netty:netty-common | 4.1.140.Final | Apache License, Version 2.0 |
| io.netty:netty-handler-proxy | 4.1.140.Final | Apache License, Version 2.0 |
| io.netty:netty-handler | 4.1.140.Final | Apache License, Version 2.0 |
| io.netty:netty-resolver-dns | 4.1.140.Final | Apache License, Version 2.0 |
| io.netty:netty-resolver | 4.1.140.Final | Apache License, Version 2.0 |
| io.netty:netty-tcnative-classes | 2.0.85.Final | The Apache Software License, Version 2.0 |
| io.netty:netty-transport-native-unix-common | 4.1.140.Final | Apache License, Version 2.0 |
| io.netty:netty-transport | 4.1.140.Final | Apache License, Version 2.0 |
| io.quarkus.arc:arc | 3.40.2.1 | Apache License, Version 2.0 |
| io.quarkus.resteasy.reactive:resteasy-reactive-common-types | 3.40.2.1 | Apache License, Version 2.0 |
| io.quarkus.resteasy.reactive:resteasy-reactive-common | 3.40.2.1 | Apache License, Version 2.0 |
| io.quarkus.resteasy.reactive:resteasy-reactive-jackson | 3.40.2.1 | Apache License, Version 2.0 |
| io.quarkus.resteasy.reactive:resteasy-reactive-vertx | 3.40.2.1 | Apache License, Version 2.0 |
| io.quarkus.resteasy.reactive:resteasy-reactive | 3.40.2.1 | Apache License, Version 2.0 |
| io.quarkus.security:quarkus-security | 2.3.2 | The Apache Software License, Version 2.0 |
| io.quarkus.vertx.utils:quarkus-vertx-utils | 3.40.2.1 | Apache License, Version 2.0 |
| io.quarkus:quarkus-arc | 3.40.2.1 | The Apache Software License, Version 2.0 |
| io.quarkus:quarkus-bootstrap-runner | 3.40.2.1 | Apache License, Version 2.0 |
| io.quarkus:quarkus-classloader-commons | 3.40.2.1 | Apache License, Version 2.0 |
| io.quarkus:quarkus-core | 3.40.2.1 | The Apache Software License, Version 2.0 |
| io.quarkus:quarkus-credentials | 3.40.2.1 | The Apache Software License, Version 2.0 |
| io.quarkus:quarkus-development-mode-spi | 3.40.2.1 | The Apache Software License, Version 2.0 |
| io.quarkus:quarkus-fs-util | 1.4.2 | Apache License, Version 2.0 |
| io.quarkus:quarkus-jackson | 3.40.2.1 | The Apache Software License, Version 2.0 |
| io.quarkus:quarkus-jsonp | 3.40.2.1 | The Apache Software License, Version 2.0 |
| io.quarkus:quarkus-mutiny | 3.40.2.1 | The Apache Software License, Version 2.0 |
| io.quarkus:quarkus-netty | 3.40.2.1 | The Apache Software License, Version 2.0 |
| io.quarkus:quarkus-rest-common | 3.40.2.1 | The Apache Software License, Version 2.0 |
| io.quarkus:quarkus-rest-jackson-common | 3.40.2.1 | The Apache Software License, Version 2.0 |
| io.quarkus:quarkus-rest-jackson | 3.40.2.1 | The Apache Software License, Version 2.0 |
| io.quarkus:quarkus-rest | 3.40.2.1 | The Apache Software License, Version 2.0 |
| io.quarkus:quarkus-security-runtime-spi | 3.40.2.1 | The Apache Software License, Version 2.0 |
| io.quarkus:quarkus-smallrye-context-propagation | 3.40.2.1 | The Apache Software License, Version 2.0 |
| io.quarkus:quarkus-tls-registry-spi | 3.40.2.1 | The Apache Software License, Version 2.0 |
| io.quarkus:quarkus-tls-registry | 3.40.2.1 | The Apache Software License, Version 2.0 |
| io.quarkus:quarkus-value-registry | 3.40.2.1 | Apache License, Version 2.0 |
| io.quarkus:quarkus-vertx-http | 3.40.2.1 | The Apache Software License, Version 2.0 |
| io.quarkus:quarkus-vertx-latebound-mdc-provider | 3.40.2.1 | The Apache Software License, Version 2.0 |
| io.quarkus:quarkus-vertx | 3.40.2.1 | The Apache Software License, Version 2.0 |
| io.quarkus:quarkus-virtual-threads | 3.40.2.1 | The Apache Software License, Version 2.0 |
| io.smallrye.certs:smallrye-private-key-pem-parser | 0.9.4 | Apache License 2.0 |
| io.smallrye.common:smallrye-common-annotation | 2.19.0 | Apache License, Version 2.0 |
| io.smallrye.common:smallrye-common-classloader | 2.19.0 | Apache License, Version 2.0 |
| io.smallrye.common:smallrye-common-constraint | 2.19.0 | Apache License, Version 2.0 |
| io.smallrye.common:smallrye-common-cpu | 2.19.0 | Apache License, Version 2.0 |
| io.smallrye.common:smallrye-common-expression | 2.19.0 | Apache License, Version 2.0 |
| io.smallrye.common:smallrye-common-function | 2.19.0 | Apache License, Version 2.0 |
| io.smallrye.common:smallrye-common-io | 2.19.0 | Apache License, Version 2.0 |
| io.smallrye.common:smallrye-common-net | 2.19.0 | Apache License, Version 2.0 |
| io.smallrye.common:smallrye-common-os | 2.19.0 | Apache License, Version 2.0 |
| io.smallrye.common:smallrye-common-ref | 2.19.0 | Apache License, Version 2.0 |
| io.smallrye.common:smallrye-common-search | 2.19.0 | Apache License, Version 2.0 |
| io.smallrye.common:smallrye-common-vertx-context | 2.19.0 | Apache License, Version 2.0 |
| io.smallrye.config:smallrye-config-common | 3.17.2 | Apache License, Version 2.0 |
| io.smallrye.config:smallrye-config-core | 3.17.2 | Apache License, Version 2.0 |
| io.smallrye.config:smallrye-config | 3.17.2 | Apache License, Version 2.0 |
| io.smallrye.reactive:mutiny-smallrye-context-propagation | 3.3.0 | Apache License, Version 2.0 |
| io.smallrye.reactive:mutiny-zero-flow-adapters | 1.2.1 | Apache License, Version 2.0 |
| io.smallrye.reactive:mutiny | 3.3.0 | Apache License, Version 2.0 |
| io.smallrye.reactive:smallrye-mutiny-vertx-auth-common | 3.23.1 | The Apache Software License, Version 2.0 |
| io.smallrye.reactive:smallrye-mutiny-vertx-bridge-common | 3.23.1 | The Apache Software License, Version 2.0 |
| io.smallrye.reactive:smallrye-mutiny-vertx-core | 3.23.1 | The Apache Software License, Version 2.0 |
| io.smallrye.reactive:smallrye-mutiny-vertx-runtime | 3.23.1 | The Apache Software License, Version 2.0 |
| io.smallrye.reactive:smallrye-mutiny-vertx-uri-template | 3.23.1 | The Apache Software License, Version 2.0 |
| io.smallrye.reactive:smallrye-mutiny-vertx-web-common | 3.23.1 | The Apache Software License, Version 2.0 |
| io.smallrye.reactive:smallrye-mutiny-vertx-web | 3.23.1 | The Apache Software License, Version 2.0 |
| io.smallrye:smallrye-context-propagation-api | 2.3.0 | The Apache Software License, Version 2.0 |
| io.smallrye:smallrye-context-propagation-storage | 2.3.0 | The Apache Software License, Version 2.0 |
| io.smallrye:smallrye-context-propagation | 2.3.0 | The Apache Software License, Version 2.0 |
| io.smallrye:smallrye-fault-tolerance-vertx | 6.11.5 | Apache License, Version 2.0 |
| io.vertx:vertx-auth-common | 4.5.36 | The Apache Software License, Version 2.0 ; Eclipse Public License - v 1.0 |
| io.vertx:vertx-bridge-common | 4.5.36 | The Apache Software License, Version 2.0 ; Eclipse Public License - v 1.0 |
| io.vertx:vertx-core | 4.5.36 | The Apache Software License, Version 2.0 ; Eclipse Public License - v 2.0 |
| io.vertx:vertx-uri-template | 4.5.36 | The Apache Software License, Version 2.0 ; Eclipse Public License - v 1.0 |
| io.vertx:vertx-web-common | 4.5.36 | The Apache Software License, Version 2.0 ; Eclipse Public License - v 1.0 |
| io.vertx:vertx-web | 4.5.36 | The Apache Software License, Version 2.0 ; Eclipse Public License - v 2.0 |
| jakarta.activation:jakarta.activation-api | 2.1.4 | EDL 1.0 |
| jakarta.annotation:jakarta.annotation-api | 3.0.0 | EPL 2.0 ; GPL2 w/ CPE |
| jakarta.el:jakarta.el-api | 6.0.1 | Eclipse Public License v. 2.0 ; GNU General Public License, version 2 with the GNU Classpath Exception |
| jakarta.enterprise:jakarta.enterprise.cdi-api | 4.1.0 | Apache License 2.0 |
| jakarta.enterprise:jakarta.enterprise.lang-model | 4.1.0 | Apache License 2.0 |
| jakarta.inject:jakarta.inject-api | 2.0.1 | The Apache Software License, Version 2.0 |
| jakarta.interceptor:jakarta.interceptor-api | 2.2.0 | EPL 2.0 ; GPL2 w/ CPE |
| jakarta.json:jakarta.json-api | 2.1.3 | Eclipse Public License 2.0 ; GNU General Public License, version 2 with the GNU Classpath Exception |
| jakarta.transaction:jakarta.transaction-api | 2.0.1 | EPL 2.0 ; GPL2 w/ CPE |
| jakarta.ws.rs:jakarta.ws.rs-api | 3.1.0 | EPL-2.0 ; GPL-2.0-with-classpath-exception |
| jakarta.xml.bind:jakarta.xml.bind-api | 4.0.5 | Eclipse Distribution License - v 1.0 |
| org.crac:crac | 1.5.0 | BSD-2-Clause |
| org.eclipse.microprofile.config:microprofile-config-api | 3.1.1 | Apache License, Version 2.0 |
| org.eclipse.microprofile.context-propagation:microprofile-context-propagation-api | 1.3 | Apache License, Version 2.0 |
| org.eclipse.parsson:parsson | 1.1.9 | Eclipse Public License 2.0 ; GNU General Public License, version 2 with the GNU Classpath Exception |
| org.jboss.logging:commons-logging-jboss-logging | 2.0.0.Final | Apache License 2.0 |
| org.jboss.logging:jboss-logging | 3.6.3.Final | Apache License 2.0 |
| org.jboss.logmanager:jboss-logmanager | 3.2.2.Final | Apache License 2.0 |
| org.jboss.slf4j:slf4j-jboss-logmanager | 2.0.2.Final | Apache License 2.0 |
| org.jboss.threads:jboss-threads | 3.9.2 | Apache License 2.0 |
| org.jctools:jctools-core | 4.0.5 | Apache License, Version 2.0 |
| org.jspecify:jspecify | 1.0.0 | The Apache License, Version 2.0 |
| org.reactivestreams:reactive-streams | 1.0.4 | MIT-0 |
| org.slf4j:slf4j-api | 2.0.18 | MIT |
| org.wildfly.common:wildfly-common | 2.0.1 | Apache License 2.0 |
| org.yaml:snakeyaml | 2.6 | Apache License, Version 2.0 |

## Bibliothèques du client

À fournir par l'application : le jar du client ne les contient pas. Source : `prototypes/java-client/pom.xml` et les POM de ses dépendances.

| Bibliothèque | Version | Licence déclarée |
| --- | --- | --- |
| com.fasterxml.jackson.core:jackson-databind | 2.23.1 | The Apache Software License, Version 2.0 |
| com.fasterxml.jackson.core:jackson-annotations | 2.23 | The Apache Software License, Version 2.0 |
| com.fasterxml.jackson.core:jackson-core | 2.23.1 | The Apache Software License, Version 2.0 |

## Environnement Java de l'image

Source : `legal/java.base/LICENSE` de l'environnement. Le dossier `legal/` porte aussi les licences des bibliothèques tierces de chaque module.

| Composant | Licence |
| --- | --- |
| Eclipse Adoptium Temurin-21.0.13.1+2 JRE | GPL-2.0-only WITH Classpath-exception-2.0 |

## Paquets du système de l'image

Source : `/usr/share/doc/<paquet>/copyright`. « Principale » est la licence de `Files: *` ; « Autres » celles que le même fichier nomme pour des parties du paquet source.

| Paquet | Version | Principale | Autres |
| --- | --- | --- | --- |
| adduser | 3.153ubuntu1 | GPL-2+ | — |
| apt | 3.2.1ubuntu0.1 | GPL-2+ | BSD-3-clause ; curl ; Expat ; GPL-2 ; GPL-2+ and curl |
| base-files | 14ubuntu6.3 | GPL-2+ | verbatim |
| base-passwd | 3.6.8 | GPL-2 | public-domain |
| bash | 5.3-2ubuntu1 | GPL-3+ | BSD-4-clause-UC ; BSD-4-clause-UC and MIT-like ; GFDL-NIV-1.3 ; GPL-2+ ; GPL-3+ with Bison exception ; Latex2e ; MIT-like ; permissive |
| bsdutils | 1:2.41.3-3ubuntu2.2 | GPL-2+ | BSD-2-clause ; BSD-3-clause ; BSD-4-clause ; BSLA ; Expat ; GPL-2 ; GPL-3+ ; ISC ; LGPL ; LGPL-2.1+ ; LGPL-2+ ; LGPL-3+ ; public-domain |
| ca-certificates | 20261130ubuntu0.26.04.1 | Non déterminé | GPL-2+ ; MPL-2.0 |
| coreutils | 9.5-1ubuntu2+0.0.0~ubuntu25 | GPL-3 | — |
| coreutils-from-uutils | 0.0.0~ubuntu25 | GPL-3 | — |
| curl | 8.18.0-1ubuntu2.8 | curl | BSD-4-Clause-UC ; curl or ISC ; FSFUL ; FSFUL or curl ; FSFULLR ; FSFULLR or GPL-2+ with Libtool exception ; GPL-2+ with Autoconf-data exception ; GPL-2+ with Libtool exception ; GPL-3+ with Autoconf-data exception ; ISC ; OLDAP-2.8 ; X11 |
| dash | 0.5.12-12ubuntu3 | BSD-3-Clause | BSD-3-clause ; GPL-2+ ; public-domain |
| debconf | 1.5.92 | BSD-2-clause | — |
| debianutils | 5.23.2build1 | GPL-2+ | public-domain ; SMAIL-GPL |
| diffutils | 1:3.12-1ubuntu0.1 | GPL-3+ | FSFAP ; FSFULLR ; GFDL-NIV-1.3 ; GPL-2+ ; GPL-3+ and FSFULLR ; GPL-3+ with autoconf exception ; GPL-3+ with texinfo exception ; LGPL-2.0+ ; LGPL-2.1+ ; LGPL-3.0+ ; LGPL-3.0+ or GPL-2+ ; public-domain ; X11 |
| dirmngr | 2.4.8-4ubuntu3.1 | GPL-3+ | BSD-3-clause ; CC0-1.0 ; Expat ; GPL-2+ ; GPL-3+ or BSD-3-clause ; LGPL-2.1+ ; LGPL-3+ ; LGPL-3+ or GPL-2+ ; permissive ; RFC-Reference ; TinySCHEME |
| dpkg | 1.23.7ubuntu1 | GPL-2+ | public-domain-s-s-d |
| e2fsprogs | 1.47.2-3ubuntu4 | GPL-2 | 0BSD ; Apache-2 ; BSD-3-Clause ; BSD-3-Clause-Variant ; BSD-4-Clause-CMU ; Expat ; GPL or MIT-US-export ; GPL-2+ ; GPL-2+ with Texinfo exception ; ISC ; Kazlib ; Latex2e ; LGPL-2 |
| findutils | 4.10.0-3build2 | GFDL-NIV-1.3+ or GFDL-NIV-1.3+ | BSD-3-clause ; BSD-3-clause or GPL-3+ ; BSD-3-clause or LGPL-2.1+ ; BSD-3-clause or LGPL-3+ ; FSFAP ; FSFULLR ; FSFULLR or GPL or LGPL ; GFDL-NIV-1.3+ ; GPL ; GPL with automake exception ; GPL-2+ ; GPL-2+ with Autoconf-data exception ; GPL-3+ ; GPL-3+ with Autoconf-data exception ; GPL-3+ with Bison-2.2 exception ; ISC ; ISC or LGPL-2.1+ ; LGPL ; LGPL-2.1+ ; LGPL-2+ ; LGPL-3 ; LGPL-3+ ; public-domain ; X11 |
| fontconfig | 2.17.1-3ubuntu1 | Non déterminé | — |
| fontconfig-config | 2.17.1-3ubuntu1 | Non déterminé | — |
| fonts-dejavu-core | 2.37-8build1 | bitstream-vera | GPL-2+ |
| fonts-dejavu-mono | 2.37-8build1 | bitstream-vera | GPL-2+ |
| gcc-16-base | 16-20260322-1ubuntu1 | Non déterminé | — |
| gnu-coreutils | 9.7-3ubuntu2.1 | GPL-3+ | BSD-4-clause-UC ; FSFULLR ; GFDL-NIV-1.3 ; GPL-3+ and BSD-4-clause-UC ; GPL-3+ and ISC ; ISC |
| gnupg | 2.4.8-4ubuntu3.1 | GPL-3+ | BSD-3-clause ; CC0-1.0 ; Expat ; GPL-2+ ; GPL-3+ or BSD-3-clause ; LGPL-2.1+ ; LGPL-3+ ; LGPL-3+ or GPL-2+ ; permissive ; RFC-Reference ; TinySCHEME |
| gpg | 2.4.8-4ubuntu3.1 | GPL-3+ | BSD-3-clause ; CC0-1.0 ; Expat ; GPL-2+ ; GPL-3+ or BSD-3-clause ; LGPL-2.1+ ; LGPL-3+ ; LGPL-3+ or GPL-2+ ; permissive ; RFC-Reference ; TinySCHEME |
| gpg-agent | 2.4.8-4ubuntu3.1 | GPL-3+ | BSD-3-clause ; CC0-1.0 ; Expat ; GPL-2+ ; GPL-3+ or BSD-3-clause ; LGPL-2.1+ ; LGPL-3+ ; LGPL-3+ or GPL-2+ ; permissive ; RFC-Reference ; TinySCHEME |
| gpgconf | 2.4.8-4ubuntu3.1 | GPL-3+ | BSD-3-clause ; CC0-1.0 ; Expat ; GPL-2+ ; GPL-3+ or BSD-3-clause ; LGPL-2.1+ ; LGPL-3+ ; LGPL-3+ or GPL-2+ ; permissive ; RFC-Reference ; TinySCHEME |
| gpgsm | 2.4.8-4ubuntu3.1 | GPL-3+ | BSD-3-clause ; CC0-1.0 ; Expat ; GPL-2+ ; GPL-3+ or BSD-3-clause ; LGPL-2.1+ ; LGPL-3+ ; LGPL-3+ or GPL-2+ ; permissive ; RFC-Reference ; TinySCHEME |
| gpgv | 2.4.8-4ubuntu3.1 | GPL-3+ | BSD-3-clause ; CC0-1.0 ; Expat ; GPL-2+ ; GPL-3+ or BSD-3-clause ; LGPL-2.1+ ; LGPL-3+ ; LGPL-3+ or GPL-2+ ; permissive ; RFC-Reference ; TinySCHEME |
| grep | 3.12-1 | GPL-3+ | BSD-3-clause ; BSD-3-clause or GPL-3+ ; FSFAP ; FSFAP or GFDL-1.3+ ; FSFUL ; FSFULLR ; FSFULLR and/or GPL and/or LGPL ; GFDL-1.3+ ; GPL ; GPL-2+ ; ISC ; ISC or LGPL-2.1+ ; LGPL ; LGPL-2.1+ ; LGPL-2+ ; LGPL-3+ ; public-domain ; X11 |
| gzip | 1.14-1~exp2ubuntu1.1 | GPL-3+ | FSF-manpages ; GFDL-1.3+-no-invariant |
| hostname | 3.25build1 | GPL-2 | — |
| init-system-helpers | 1.69 | BSD-3-clause | GPL-2+ |
| libacl1 | 2.3.2-2 | GPL-2+ | LGPL-2+ |
| libapt-pkg7.0 | 3.2.1ubuntu0.1 | GPL-2+ | BSD-3-clause ; curl ; Expat ; GPL-2 ; GPL-2+ and curl |
| libassuan9 | 3.0.2-2build1 | LGPL-2.1+ | FSFULLR ; FSFULLRWD ; GPL-2.with.nonstandard.Autoconf-data.exception ; GPL-2+ with Autoconf-data exception ; GPL-2+ with Libtool exception ; GPL-3+ ; GPL-3+ with Autoconf-2.0~Archive exception ; GPL-3+ with Autoconf-data exception ; LGPL-2.1 ; LGPL-3+ ; X11 |
| libattr1 | 1:2.5.2-4ubuntu0.1 | GPL-2+ | LGPL-2+ |
| libaudit-common | 1:4.1.2-1ubuntu0.1 | GPL-2 | LGPL-2.1 |
| libaudit1 | 1:4.1.2-1ubuntu0.1 | GPL-2 | LGPL-2.1 |
| libblkid1 | 2.41.3-3ubuntu2.2 | GPL-2+ | BSD-2-clause ; BSD-3-clause ; BSD-4-clause ; BSLA ; Expat ; GPL-2 ; GPL-3+ ; ISC ; LGPL ; LGPL-2.1+ ; LGPL-2+ ; LGPL-3+ ; public-domain |
| libbrotli1 | 1.2.0-3ubuntu0.1 | MIT | — |
| libbsd0 | 0.12.2-2build2 | BSD-3-clause | Beerware ; BSD-2-clause ; BSD-2-clause-author ; BSD-2-clause-NetBSD ; BSD-2-clause-verbatim ; BSD-3-clause-author ; BSD-3-clause-John-Birrell ; BSD-3-clause-Regents ; BSD-3-clause-Regents and BSD-2-clause-NetBSD ; BSD-5-clause-Peter-Wemm ; Expat ; ISC ; ISC-Original ; public-domain |
| libbz2-1.0 | 1.0.8-6ubuntu0.1 | BSD-variant | GPL-2 |
| libc-bin | 2.43-2ubuntu2.7 | LGPL-2.1+ | BSD-2-clause ; BSD-2-clause or GPL-2 ; BSD-3-clause-Berkeley ; BSD-3-clause-Berkeley and BSD-3-clause-WIDE ; BSD-3-clause-Berkeley and DEC ; BSD-3-clause-Berkeley and DEC and IBM and ISC ; BSD-3-clause-Berkeley and DEC and ISC ; BSD-3-clause-Berkeley and DEC and ISC and LGPL-2.1+ ; BSD-3-clause-Berkeley and DEC and LGPL-2.1+ ; BSD-3-clause-Berkeley and ISC ; BSD-3-clause-Berkeley and LGPL-2.1+ ; BSD-3-clause-Berkeley and LGPL-2.1+ and Univ-Coimbra ; BSD-3-clause-Carnegie ; BSD-3-clause-Oracle ; BSD-3-clause-WIDE ; BSD-like-Spencer ; BSL-1.0 ; Carnegie ; Carnegie and LGPL-2.1+ ; CORE-MATH ; DEC ; FSFAP ; GFDL-1.3 ; GPL-2 ; GPL-2+ ; GPL-2+-with-link-exception ; GPL-3+ ; IBM ; IBM and ISC ; Inner-Net ; Inner-Net and LGPL-2.1+ ; ISC ; ISC and LGPL-2.1+ ; LGPL-2.1+ and GPL-2 ; LGPL-2.1+ and SunPro ; LGPL-2.1+-with-link-exception ; LGPL-2+ ; LGPL-3+ ; MIT-like-Lord ; PCRE ; public-domain ; SunPro ; Unicode-DFS-2016 ; Univ-Coimbra |
| libc-gconv-modules-extra | 2.43-2ubuntu2.7 | LGPL-2.1+ | BSD-2-clause ; BSD-2-clause or GPL-2 ; BSD-3-clause-Berkeley ; BSD-3-clause-Berkeley and BSD-3-clause-WIDE ; BSD-3-clause-Berkeley and DEC ; BSD-3-clause-Berkeley and DEC and IBM and ISC ; BSD-3-clause-Berkeley and DEC and ISC ; BSD-3-clause-Berkeley and DEC and ISC and LGPL-2.1+ ; BSD-3-clause-Berkeley and DEC and LGPL-2.1+ ; BSD-3-clause-Berkeley and ISC ; BSD-3-clause-Berkeley and LGPL-2.1+ ; BSD-3-clause-Berkeley and LGPL-2.1+ and Univ-Coimbra ; BSD-3-clause-Carnegie ; BSD-3-clause-Oracle ; BSD-3-clause-WIDE ; BSD-like-Spencer ; BSL-1.0 ; Carnegie ; Carnegie and LGPL-2.1+ ; CORE-MATH ; DEC ; FSFAP ; GFDL-1.3 ; GPL-2 ; GPL-2+ ; GPL-2+-with-link-exception ; GPL-3+ ; IBM ; IBM and ISC ; Inner-Net ; Inner-Net and LGPL-2.1+ ; ISC ; ISC and LGPL-2.1+ ; LGPL-2.1+ and GPL-2 ; LGPL-2.1+ and SunPro ; LGPL-2.1+-with-link-exception ; LGPL-2+ ; LGPL-3+ ; MIT-like-Lord ; PCRE ; public-domain ; SunPro ; Unicode-DFS-2016 ; Univ-Coimbra |
| libc6 | 2.43-2ubuntu2.7 | LGPL-2.1+ | BSD-2-clause ; BSD-2-clause or GPL-2 ; BSD-3-clause-Berkeley ; BSD-3-clause-Berkeley and BSD-3-clause-WIDE ; BSD-3-clause-Berkeley and DEC ; BSD-3-clause-Berkeley and DEC and IBM and ISC ; BSD-3-clause-Berkeley and DEC and ISC ; BSD-3-clause-Berkeley and DEC and ISC and LGPL-2.1+ ; BSD-3-clause-Berkeley and DEC and LGPL-2.1+ ; BSD-3-clause-Berkeley and ISC ; BSD-3-clause-Berkeley and LGPL-2.1+ ; BSD-3-clause-Berkeley and LGPL-2.1+ and Univ-Coimbra ; BSD-3-clause-Carnegie ; BSD-3-clause-Oracle ; BSD-3-clause-WIDE ; BSD-like-Spencer ; BSL-1.0 ; Carnegie ; Carnegie and LGPL-2.1+ ; CORE-MATH ; DEC ; FSFAP ; GFDL-1.3 ; GPL-2 ; GPL-2+ ; GPL-2+-with-link-exception ; GPL-3+ ; IBM ; IBM and ISC ; Inner-Net ; Inner-Net and LGPL-2.1+ ; ISC ; ISC and LGPL-2.1+ ; LGPL-2.1+ and GPL-2 ; LGPL-2.1+ and SunPro ; LGPL-2.1+-with-link-exception ; LGPL-2+ ; LGPL-3+ ; MIT-like-Lord ; PCRE ; public-domain ; SunPro ; Unicode-DFS-2016 ; Univ-Coimbra |
| libcap-ng0 | 0.8.5-4build5 | LGPL-2.1+ | GPL-2+ ; GPL-3 |
| libcom-err2 | 1.47.2-3ubuntu4 | GPL-2 | 0BSD ; Apache-2 ; BSD-3-Clause ; BSD-3-Clause-Variant ; BSD-4-Clause-CMU ; Expat ; GPL or MIT-US-export ; GPL-2+ ; GPL-2+ with Texinfo exception ; ISC ; Kazlib ; Latex2e ; LGPL-2 |
| libcrypt1 | 1:4.5.1-1 | Non déterminé | — |
| libcurl4t64 | 8.18.0-1ubuntu2.8 | curl | BSD-4-Clause-UC ; curl or ISC ; FSFUL ; FSFUL or curl ; FSFULLR ; FSFULLR or GPL-2+ with Libtool exception ; GPL-2+ with Autoconf-data exception ; GPL-2+ with Libtool exception ; GPL-3+ with Autoconf-data exception ; ISC ; OLDAP-2.8 ; X11 |
| libdb5.3t64 | 5.3.28+dfsg2-10ubuntu1 | Sleepycat and BSD-3-clause | Artistic or BSD-3-clause ; BSD-3-clause ; BSD-3-clause-fjord ; GPL ; GPL or Artistic ; GPL-3 ; MIT-old ; Ms-PL ; Sleepycat ; TCL-like ; X11 ; zlib |
| libdebconfclient0 | 0.280ubuntu1 | BSD-2-Clause | BSD-2-clause ; GPL-2+ |
| libexpat1 | 2.7.4-1ubuntu0.4 | MIT | — |
| libext2fs2t64 | 1.47.2-3ubuntu4 | GPL-2 | 0BSD ; Apache-2 ; BSD-3-Clause ; BSD-3-Clause-Variant ; BSD-4-Clause-CMU ; Expat ; GPL or MIT-US-export ; GPL-2+ ; GPL-2+ with Texinfo exception ; ISC ; Kazlib ; Latex2e ; LGPL-2 |
| libffi8 | 3.5.2-4 | Expat | GPL ; GPL-2+ ; GPL-3+ ; MPL-1.1 or GPL-2+ or LGPL-2.1+ ; public-domain ; X11 |
| libfontconfig1 | 2.17.1-3ubuntu1 | Non déterminé | — |
| libfreetype6 | 2.14.2+dfsg-1ubuntu0.2 | FTL | BSD-3-Clause ; BSL-1.0 ; Expat ; FSFAP ; FTL and Expat ; GPL-2+ ; GPL-3+ ; MIT-Modern-Variant ; MIT-SMC ; OpenGroup-MIT ; Public-Domain ; Zlib |
| libgcc-s1 | 16-20260322-1ubuntu1 | Non déterminé | — |
| libgcrypt20 | 1.12.0-2ubuntu1.1 | Non déterminé | — |
| libgmp10 | 2:6.3.0+dfsg-5ubuntu2 | GPL-2+ or LGPL-3+ | GPL-2+ ; GPL-3+ ; GPL-3+ with Bison exception ; LGPL-3+ |
| libgnutls30t64 | 3.8.12-2ubuntu1.1 | Non déterminé | — |
| libgpg-error0 | 1.58-2 | LGPL-2.1+ | BSD-3-clause ; g10-permissive ; GPL-3+ ; LGPL-2.1+ or BSD-3-clause |
| libgssapi-krb5-2 | 1.22.1-2ubuntu4.3 | Non déterminé | — |
| libhogweed6t64 | 3.10.2-1 | LGPL-3+ or GPL-2+ | Expat ; GAP ; GPL-2 ; GPL-2+ ; GPL-3+ with Autoconf exception ; LGPL-2+ ; LGPL-3+ ; public-domain |
| libidn2-0 | 2.3.8-4build1 | GPL-3+ | Expat ; FSFAP ; GPL-2+ ; LGPL-2.1+ ; LGPL-3+ ; LGPL-3+ or GPL-2+ ; Unicode |
| libk5crypto3 | 1.22.1-2ubuntu4.3 | Non déterminé | — |
| libkeyutils1 | 1.6.3-6ubuntu3 | GPL-2+ | LGPL-2+ |
| libkrb5-3 | 1.22.1-2ubuntu4.3 | Non déterminé | — |
| libkrb5support0 | 1.22.1-2ubuntu4.3 | Non déterminé | — |
| libksba8 | 1.6.7-2build1 | Non déterminé | — |
| libldap-common | 2.6.10+dfsg-1ubuntu5 | OpenLDAP-2.8 | Beerware ; BSD-3-clause ; BSD-3-clause-California ; BSD-3-clause-variant ; BSD-4-clause-California ; Expat ; Expat-ISC ; Expat-UNM ; F5 ; FSF-unlimited ; FSF-unlimited and GPL-2+ with Autoconf exception ; FSF-unlimited and GPL-2+ with Libtool exception ; FSF-unlimited and OpenLDAP-2.8 ; GPL-2+ ; GPL-2+ with Autoconf exception ; GPL-2+ with Libtool exception ; GPL-2+ with Libtool exception and GPL-3+ with Libtool exception and GPL-3+ ; GPL-3+ ; GPL-3+ with Autoconf exception ; GPL-3+ with Libtool exception ; JCG ; MIT-XC ; NeoSoft-permissive ; OpenLDAP-2.8 and Beerware ; OpenLDAP-2.8 and BSD-3-clause ; OpenLDAP-2.8 and BSD-3-clause-variant ; OpenLDAP-2.8 and BSD-4-clause-California ; OpenLDAP-2.8 and Expat ; OpenLDAP-2.8 and Expat-ISC ; OpenLDAP-2.8 and Expat-UNM ; OpenLDAP-2.8 and FSF-unlimited and GPL-2+ with Libtool exception ; OpenLDAP-2.8 and JCG and UMich ; OpenLDAP-2.8 and UMich ; OpenLDAP-2.8 and UMich and F5 ; public-domain ; UMich |
| libldap2 | 2.6.10+dfsg-1ubuntu5 | OpenLDAP-2.8 | Beerware ; BSD-3-clause ; BSD-3-clause-California ; BSD-3-clause-variant ; BSD-4-clause-California ; Expat ; Expat-ISC ; Expat-UNM ; F5 ; FSF-unlimited ; FSF-unlimited and GPL-2+ with Autoconf exception ; FSF-unlimited and GPL-2+ with Libtool exception ; FSF-unlimited and OpenLDAP-2.8 ; GPL-2+ ; GPL-2+ with Autoconf exception ; GPL-2+ with Libtool exception ; GPL-2+ with Libtool exception and GPL-3+ with Libtool exception and GPL-3+ ; GPL-3+ ; GPL-3+ with Autoconf exception ; GPL-3+ with Libtool exception ; JCG ; MIT-XC ; NeoSoft-permissive ; OpenLDAP-2.8 and Beerware ; OpenLDAP-2.8 and BSD-3-clause ; OpenLDAP-2.8 and BSD-3-clause-variant ; OpenLDAP-2.8 and BSD-4-clause-California ; OpenLDAP-2.8 and Expat ; OpenLDAP-2.8 and Expat-ISC ; OpenLDAP-2.8 and Expat-UNM ; OpenLDAP-2.8 and FSF-unlimited and GPL-2+ with Libtool exception ; OpenLDAP-2.8 and JCG and UMich ; OpenLDAP-2.8 and UMich ; OpenLDAP-2.8 and UMich and F5 ; public-domain ; UMich |
| liblz4-1 | 1.10.0-8 | GPL-2+ | BSD-2-clause ; BSD-2-clause or GPL-2+ |
| liblzma5 | 5.8.3-1ubuntu0.1 | 0BSD | FSFUL ; FSFULLR ; GPL-2+ ; GPL-3.0-or-later-WITH-Autoconf-exception-macro ; LGPL-2.1+ ; none ; PD ; PD-debian ; permissive-nowarranty |
| libmd0 | 1.1.0-2build4 | BSD-3-clause | Beerware ; BSD-2-clause ; BSD-2-clause-NetBSD ; BSD-3-clause-Aaron-D-Gifford ; ISC ; public-domain-md4 ; public-domain-md5 ; public-domain-sha1 |
| libmount1 | 2.41.3-3ubuntu2.2 | GPL-2+ | BSD-2-clause ; BSD-3-clause ; BSD-4-clause ; BSLA ; Expat ; GPL-2 ; GPL-3+ ; ISC ; LGPL ; LGPL-2.1+ ; LGPL-2+ ; LGPL-3+ ; public-domain |
| libncursesw6 | 6.6+20251231-1 | MIT/X11 | BSD-3-clause ; X11 |
| libnettle8t64 | 3.10.2-1 | LGPL-3+ or GPL-2+ | Expat ; GAP ; GPL-2 ; GPL-2+ ; GPL-3+ with Autoconf exception ; LGPL-2+ ; LGPL-3+ ; public-domain |
| libnghttp2-14 | 1.68.0-2ubuntu0.2 | Expat | all-permissive ; BSD-2-clause ; GPL-3+ with autoconf exception ; MIT |
| libnpth0t64 | 1.8-3build1 | LGPL-2.1+ | — |
| libp11-kit0 | 0.26.2-2 | BSD-3-clause | Apache-2.0 ; customFSFULLRWD ; FSFAP ; FSFULLR ; GPL-2+ with Autoconf-data exception ; GPL-3+ with Autoconf-data exception ; ISC ; LGPL-2.1+ ; X11 |
| libpam-modules | 1.7.0-5ubuntu3.2 | BSD-3-clause or GPL | Beerware ; BSD-tcp_wrappers ; GPL-2 ; GPL-2+ ; GPL-3 ; GPL-3+ with Bison exception ; LGPL-2+ ; public-domain |
| libpam-modules-bin | 1.7.0-5ubuntu3.2 | BSD-3-clause or GPL | Beerware ; BSD-tcp_wrappers ; GPL-2 ; GPL-2+ ; GPL-3 ; GPL-3+ with Bison exception ; LGPL-2+ ; public-domain |
| libpam-runtime | 1.7.0-5ubuntu3.2 | BSD-3-clause or GPL | Beerware ; BSD-tcp_wrappers ; GPL-2 ; GPL-2+ ; GPL-3 ; GPL-3+ with Bison exception ; LGPL-2+ ; public-domain |
| libpam0g | 1.7.0-5ubuntu3.2 | BSD-3-clause or GPL | Beerware ; BSD-tcp_wrappers ; GPL-2 ; GPL-2+ ; GPL-3 ; GPL-3+ with Bison exception ; LGPL-2+ ; public-domain |
| libpcre2-8-0 | 10.46-1ubuntu0.1 | BSD-3-clause-Cambridge with BINARY LIBRARY-LIKE PACKAGES exception | BSD-2-clause ; BSD-3-clause ; public-domain ; X11 |
| libpng16-16t64 | 1.6.57-1ubuntu0.1 | libpng | Apache-2.0 ; BSD-3-clause ; BSD-like-with-advertising-clause ; expat ; GPL-2+ ; GPL-2+ or BSD-like-with-advertising-clause ; libpng OR Apache-2.0 OR BSD-3-clause |
| libproc2-0 | 2:4.0.4-9ubuntu1 | LGPL-2.1+ | GPL-2.0+ ; LGPL-2.0+ |
| libpsl5t64 | 0.21.2-1.1build2 | MIT | Chromium ; gnulib |
| libreadline8t64 | 8.3-4 | GPL-3+ | GFDL-NIV-1.3+ ; GPL-2+ ; GPL-3 ; ISC-no-attribution |
| librtmp1 | 2.4+20151223.gitfa8646d.1-3 | GPL-2+ | LGPL-2.1+ |
| libsasl2-2 | 2.1.28+dfsg1-9ubuntu3.1 | BSD-3-Clause-Attribution | BSD-2-clause ; BSD-2-clause and MIT-CMU ; BSD-2.2-clause ; BSD-3-clause ; BSD-3-Clause-Attribution and IBM-as-is ; BSD-3-Clause-Attribution and MIT-Export ; BSD-3-clause-JANET ; BSD-3-clause-JANET and BSD-3-Clause-Attribution ; BSD-3-clause-PADL ; BSD-3-clause-PADL and MIT-OpenVision ; BSD-4-clause-UC ; FSFULLR ; FSFULLR and MIT-CMU ; GPL-3 ; GPL-3+ ; IBM-as-is ; MIT-CMU ; MIT-Export ; MIT-OpenVision ; OpenLDAP ; RSA-MD |
| libsasl2-modules-db | 2.1.28+dfsg1-9ubuntu3.1 | BSD-3-Clause-Attribution | BSD-2-clause ; BSD-2-clause and MIT-CMU ; BSD-2.2-clause ; BSD-3-clause ; BSD-3-Clause-Attribution and IBM-as-is ; BSD-3-Clause-Attribution and MIT-Export ; BSD-3-clause-JANET ; BSD-3-clause-JANET and BSD-3-Clause-Attribution ; BSD-3-clause-PADL ; BSD-3-clause-PADL and MIT-OpenVision ; BSD-4-clause-UC ; FSFULLR ; FSFULLR and MIT-CMU ; GPL-3 ; GPL-3+ ; IBM-as-is ; MIT-CMU ; MIT-Export ; MIT-OpenVision ; OpenLDAP ; RSA-MD |
| libseccomp2 | 2.6.0-2ubuntu5 | LGPL-2.1 | — |
| libselinux1 | 3.9-4build1 | public-domain | GPL-2 |
| libsemanage-common | 3.9-1build1 | LGPL-2.1+ | GPL-2 |
| libsemanage2 | 3.9-1build1 | LGPL-2.1+ | GPL-2 |
| libsepol2 | 3.9-2 | LGPL-2.1+ | GPL-2 ; GPL-2+ ; Zlib |
| libsmartcols1 | 2.41.3-3ubuntu2.2 | GPL-2+ | BSD-2-clause ; BSD-3-clause ; BSD-4-clause ; BSLA ; Expat ; GPL-2 ; GPL-3+ ; ISC ; LGPL ; LGPL-2.1+ ; LGPL-2+ ; LGPL-3+ ; public-domain |
| libsqlite3-0 | 3.46.1-9ubuntu0.5 | public-domain | GPL-2+ |
| libss2 | 1.47.2-3ubuntu4 | GPL-2 | 0BSD ; Apache-2 ; BSD-3-Clause ; BSD-3-Clause-Variant ; BSD-4-Clause-CMU ; Expat ; GPL or MIT-US-export ; GPL-2+ ; GPL-2+ with Texinfo exception ; ISC ; Kazlib ; Latex2e ; LGPL-2 |
| libssh2-1t64 | 1.11.1-1ubuntu0.26.04.4 | BSD3 | ISC |
| libssl3t64 | 3.5.5-1ubuntu3.7 | Apache-2.0 | Artistic ; Artistic or GPL-1+ ; GPL-1+ |
| libstdc++6 | 16-20260322-1ubuntu1 | Non déterminé | — |
| libsystemd0 | 259.9-0ubuntu0.1 | LGPL-2.1+ | CC0-1.0 ; Expat ; GPL-2 with Linux-syscall-note exception ; GPL-2+ ; public-domain |
| libtasn1-6 | 4.21.0-2 | Non déterminé | — |
| libtinfo6 | 6.6+20251231-1 | MIT/X11 | BSD-3-clause ; X11 |
| libudev1 | 259.9-0ubuntu0.1 | LGPL-2.1+ | CC0-1.0 ; Expat ; GPL-2 with Linux-syscall-note exception ; GPL-2+ ; public-domain |
| libunistring5 | 1.3-2build1 | GPL-3+ | bsd-3-clause ; BSD-3-clause or LGPL-2.1+ ; BSD-3-clause or LGPL-3+ ; FreeSoftware ; gfdl-1.2+ ; GFDL-1.2+ or GPL-3+ or LGPL-3 ; gfdl-1.3+ ; GFDL-1.3+ ; GPL-2+ ; GPL-2+ with distribution exception ; GPL-2+ with distribution exception, Expat and GPL-2+ ; isc ; ISC or LGPL-2.1+ ; LGPL-2.1+ ; LGPL-2+ ; LGPL-2+ or LGPL-3+ ; LGPL-3 ; LGPL-3+ ; public-domain ; unicode-dfs-2016 ; Unicode-DFS-2016 ; X11 |
| libuuid1 | 2.41.3-3ubuntu2.2 | GPL-2+ | BSD-2-clause ; BSD-3-clause ; BSD-4-clause ; BSLA ; Expat ; GPL-2 ; GPL-3+ ; ISC ; LGPL ; LGPL-2.1+ ; LGPL-2+ ; LGPL-3+ ; public-domain |
| libxxhash0 | 0.8.3-2build1 | BSD-2-clause | BSD-2-clause or GPL-2+ ; GPL-2+ |
| libzstd1 | 1.5.7+dfsg-3 | BSD-3-clause or GPL-2 | BSD-3-clause ; Expat ; GPL-2 ; zlib |
| locales | 2.43-2ubuntu2.7 | LGPL-2.1+ | BSD-2-clause ; BSD-2-clause or GPL-2 ; BSD-3-clause-Berkeley ; BSD-3-clause-Berkeley and BSD-3-clause-WIDE ; BSD-3-clause-Berkeley and DEC ; BSD-3-clause-Berkeley and DEC and IBM and ISC ; BSD-3-clause-Berkeley and DEC and ISC ; BSD-3-clause-Berkeley and DEC and ISC and LGPL-2.1+ ; BSD-3-clause-Berkeley and DEC and LGPL-2.1+ ; BSD-3-clause-Berkeley and ISC ; BSD-3-clause-Berkeley and LGPL-2.1+ ; BSD-3-clause-Berkeley and LGPL-2.1+ and Univ-Coimbra ; BSD-3-clause-Carnegie ; BSD-3-clause-Oracle ; BSD-3-clause-WIDE ; BSD-like-Spencer ; BSL-1.0 ; Carnegie ; Carnegie and LGPL-2.1+ ; CORE-MATH ; DEC ; FSFAP ; GFDL-1.3 ; GPL-2 ; GPL-2+ ; GPL-2+-with-link-exception ; GPL-3+ ; IBM ; IBM and ISC ; Inner-Net ; Inner-Net and LGPL-2.1+ ; ISC ; ISC and LGPL-2.1+ ; LGPL-2.1+ and GPL-2 ; LGPL-2.1+ and SunPro ; LGPL-2.1+-with-link-exception ; LGPL-2+ ; LGPL-3+ ; MIT-like-Lord ; PCRE ; public-domain ; SunPro ; Unicode-DFS-2016 ; Univ-Coimbra |
| login | 1:4.16.0-2+really2.41.3-3ubuntu2.2 | GPL-2+ | BSD-2-clause ; BSD-3-clause ; BSD-4-clause ; BSLA ; Expat ; GPL-2 ; GPL-3+ ; ISC ; LGPL ; LGPL-2.1+ ; LGPL-2+ ; LGPL-3+ ; public-domain |
| login.defs | 1:4.17.4-2ubuntu3 | BSD-3-clause | GPL-1 ; GPL-2+ |
| logsave | 1.47.2-3ubuntu4 | GPL-2 | 0BSD ; Apache-2 ; BSD-3-Clause ; BSD-3-Clause-Variant ; BSD-4-Clause-CMU ; Expat ; GPL or MIT-US-export ; GPL-2+ ; GPL-2+ with Texinfo exception ; ISC ; Kazlib ; Latex2e ; LGPL-2 |
| mawk | 1.3.4.20260129-1 | GPL-2.0-only | CC-BY-3.0 ; X11 |
| mount | 2.41.3-3ubuntu2.2 | GPL-2+ | BSD-2-clause ; BSD-3-clause ; BSD-4-clause ; BSLA ; Expat ; GPL-2 ; GPL-3+ ; ISC ; LGPL ; LGPL-2.1+ ; LGPL-2+ ; LGPL-3+ ; public-domain |
| ncurses-base | 6.6+20251231-1 | MIT/X11 | BSD-3-clause ; X11 |
| ncurses-bin | 6.6+20251231-1 | MIT/X11 | BSD-3-clause ; X11 |
| openssl | 3.5.5-1ubuntu3.7 | Apache-2.0 | Artistic ; Artistic or GPL-1+ ; GPL-1+ |
| openssl-provider-legacy | 3.5.5-1ubuntu3.7 | Apache-2.0 | Artistic ; Artistic or GPL-1+ ; GPL-1+ |
| p11-kit | 0.26.2-2 | BSD-3-clause | Apache-2.0 ; customFSFULLRWD ; FSFAP ; FSFULLR ; GPL-2+ with Autoconf-data exception ; GPL-3+ with Autoconf-data exception ; ISC ; LGPL-2.1+ ; X11 |
| p11-kit-modules | 0.26.2-2 | BSD-3-clause | Apache-2.0 ; customFSFULLRWD ; FSFAP ; FSFULLR ; GPL-2+ with Autoconf-data exception ; GPL-3+ with Autoconf-data exception ; ISC ; LGPL-2.1+ ; X11 |
| passwd | 1:4.17.4-2ubuntu3 | BSD-3-clause | GPL-1 ; GPL-2+ |
| perl-base | 5.40.1-7ubuntu0.4 | GPL-1+ or Artistic | Artistic ; Artistic or GPL-1+ ; Artistic or GPL-1+ or Artistic-dist ; Artistic-2 ; Artistic-dist ; BSD-3-clause ; BSD-3-clause-GENERIC ; BSD-3-clause-with-weird-numbering ; BSD-4-clause-POWERDOG ; BZIP ; CC0-1.0 ; DONT-CHANGE-THE-GPL ; Expat ; Expat or GPL-1+ or Artistic ; FSFAP ; GPL-1+ ; GPL-1+ or Artistic or Artistic-dist ; GPL-1+ or Artistic, and BSD-3-clause-GENERIC ; GPL-1+ or Artistic, and BSD-4-clause-POWERDOG ; GPL-1+ or Artistic, and Expat ; GPL-1+ or Artistic, and Unicode ; GPL-2+ ; GPL-2+ or Artistic ; GPL-3+-WITH-BISON-EXCEPTION ; LGPL-2.1 ; REGCOMP ; REGCOMP, and GPL-1+ or Artistic ; SDBM-PUBLIC-DOMAIN ; TEXT-TABS ; Unicode ; ZLIB |
| pinentry-curses | 1.3.2-3ubuntu1 | GPL-2+ | GPL-2 ; LGPL-3+ ; LGPL-3+ or GPL-2+ ; X11 |
| procps | 2:4.0.4-9ubuntu1 | LGPL-2.1+ | GPL-2.0+ ; LGPL-2.0+ |
| readline-common | 8.3-4 | GPL-3+ | GFDL-NIV-1.3+ ; GPL-2+ ; GPL-3 ; ISC-no-attribution |
| rust-coreutils | 0.10.0-1ubuntu2~26.04.1 | MIT | Apache-2.0 ; CC-BY-4.0 ; MIT or Apache-2.0 ; permissive |
| sed | 4.9-2ubuntu1 | GPL-3+ | BSD-4-clause-UC ; BSL-1 ; GFDL-NIV-1.3+ ; GPL-3+ and ISC ; ISC ; pcre ; X11 |
| sensible-utils | 0.0.26build1 | GPL-2+ | All-permissive ; configure ; installsh |
| sysvinit-utils | 3.15-5ubuntu1 | GPL-2.0+ | GPL-2.0 ; GPL-3.0 ; LGPL-2.1+ |
| tar | 1.35+dfsg-4ubuntu0.4 | GPL-3+ | GPL-2+ ; GPL-3+ with Bison exception ; LGPL-2.1+ ; LGPL-3+ |
| tzdata | 2026f-0ubuntu0.26.04.1 | public-domain | ICU |
| ubuntu-keyring | 2023.11.28.1build1 | Non déterminé | — |
| util-linux | 2.41.3-3ubuntu2.2 | GPL-2+ | BSD-2-clause ; BSD-3-clause ; BSD-4-clause ; BSLA ; Expat ; GPL-2 ; GPL-3+ ; ISC ; LGPL ; LGPL-2.1+ ; LGPL-2+ ; LGPL-3+ ; public-domain |
| wget | 1.25.0-2ubuntu4.4 | Non déterminé | — |
| zlib1g | 1:1.3.dfsg+really1.3.1-1ubuntu3.2 | Zlib | — |
