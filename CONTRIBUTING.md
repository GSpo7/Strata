# Contributing to Strata

Thanks for helping! Strata is community maintained, and contributions of all kinds are welcome: bug reports, pull requests, translations and documentation fixes.

## Reporting bugs

Open an issue at <https://github.com/disbishxb/Strata/issues> and include:

- Strata version and where you got it (GitHub Releases, CI build, self-built)
- Android version and device/ABI
- Steps to reproduce, expected and actual behavior
- Logs or screenshots if possible

## Pull requests

1. Fork the repository and create a branch from `main`.
2. Keep changes focused; one topic per PR.
3. Follow the existing code style and run a debug build before pushing:

   ```bash
   ./gradlew :app:assembleDebug
   ```

4. Describe what changed and why in the PR description.

## Translations

The app ships English, Persian, Russian, Chinese (Simplified) and Japanese. README translations live in `README_FA.md`, `README_RU.md`, `README_CN.md` and `README_JA.md`. If you want to add or fix a translation, open a PR with the changed file and mention the language.

## Code of conduct

Be respectful and constructive. Harassment or personal attacks are not tolerated.

## License

By contributing, you agree that your contributions are licensed under the [GNU AGPL v3.0 or later](LICENSE).