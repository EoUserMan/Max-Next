# Shizuku-Max

Shizuku-Max is an Android system utility project focused on Shizuku-compatible service management and a Material You interface.

## Project status

This repository starts with a buildable Android application shell and CI workflow. The complete Shizuku server/bootstrap implementation and the advanced MAX modules are planned as subsequent development milestones; UI entries do not imply those systems are already operational.

## Planned modules

- Shizuku service dashboard and app authorization
- MAX Control
- MAX Terminal and Shell
- MAX Automation
- MAX Developer
- MAX App Manager
- MAX File Manager with Storage Access Framework and Shizuku-backed access where supported

## Build

GitHub Actions builds a debug APK on pushes and manual runs. The application currently uses the Shizuku package identifier `moe.shizuku.privileged.api`; this means it cannot be installed alongside another app using that same identifier, and signing keys must match for in-place updates.

## License

The project will document third-party licenses and attribution as upstream components are integrated. Shizuku is an independent upstream project; see https://github.com/RikkaApps/Shizuku and https://github.com/RikkaApps/Shizuku-API.
