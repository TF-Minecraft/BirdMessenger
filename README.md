# BirdMessenger

> Character-to-character letter delivery for TF-Minecraft.

BirdMessenger turns written correspondence into an in-world activity. Players send a letter from a bird coop or mailbox, choose a recipient's roleplay character, and wait for the bird's journey to finish. Mail belongs to the intended character, even when their player is offline or playing someone else.

## Features

- **Character recipients** — choose and confirm a recipient through an in-game character picker connected to RPCharacters.
- **Recipient opt-out** — characters can be hidden from the recipient list through RPCharacters; already-sent mail still arrives.
- **Physical letters** — send supported blank, sealed, or opened letter items while preserving the item and its contents.
- **Sealed correspondence** — sign letters with their own title and break the seal when opening them to read.
- **Travel time** — delivery time follows the distance to the recipient's character location; the departure message can show the estimated arrival.
- **Pending deliveries** — letters wait until their recipient is online and using the correct character; in-flight mail resumes after a restart.
- **Delivery feedback** — sender and recipient receive messages and bird-themed sound feedback as correspondence progresses.
- **Letters after a death** — letters waiting for a dead character go to their will heir, or back to whoever wrote them.
- **Optional Discord notices** — TFMCWeb integration can notify linked recipients when a letter's flight completes.

The mailbox interaction protects against accidental ordinary left-click breaking, while deliberate sneak-breaking remains available. Sending, recipient selection, and confirmation all happen in game, keeping correspondence close to the roleplay world.

## Documentation

[Project documentation](https://github.com/TF-Minecraft/Docs/blob/main/projects/BirdMessenger/README.md)

Technical documentation is maintained in [TF-Minecraft/Docs](https://github.com/TF-Minecraft/Docs).

## Tests

With Java 21 and the [build dependencies](https://github.com/TF-Minecraft/Docs/blob/main/projects/BirdMessenger/README.md#build-and-dependencies) prepared,
run `mvn clean verify`.

JUnit 5 and Mockito cover letters, recipient selection, delivery, persistence, estates
and plugin boundaries without starting a live Minecraft server.
`mvn clean verify` requires 100% production line coverage with no class or package
exclusions. JaCoCo writes `target/site/jacoco/index.html` and
`target/site/jacoco/jacoco.xml`; Surefire results are in `target/surefire-reports/`.
The Build workflow uploads both report directories. The gate measures lines;
it does not require 100% branch coverage or replace testing on a live server.

## License

Copyright (c) 2026 TF-Minecraft contributors.

TF-Minecraft-authored material in this repository is licensed under the
[Artistic License 2.0](LICENSE). Third-party dependencies and bundled material
retain their own licenses.
