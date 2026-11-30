# Install JobLens Finish Form 0.1.4

JobLens Finish Form is currently a **developer preview** distributed as a ZIP file. It is not yet
listed in the Chrome Web Store, so Chrome requires Developer mode and a one-time **Load unpacked**
installation.

## Before installing

1. Open [JobLens setup](https://joblens-demo.onrender.com/setup).
2. Create and activate a profile using synthetic or redacted information while this preview is under
   review.
3. Keep the JobLens tab and the application-form tab in the same Chrome profile. The extension uses
   the active JobLens workspace cookie; it does not contain a provider key.

## Install from the release ZIP

1. Download `joblens-finish-form-0.1.4.zip` from the
   [JobLens Finish Form 0.1.4 release](https://github.com/2309ankit/joblens/releases/tag/finish-form-v0.1.4).
2. Unzip the download.
3. Open `chrome://extensions` in Chrome.
4. Turn on **Developer mode**.
5. Select **Load unpacked** and choose the unzipped `joblens-finish-form-0.1.4` folder.
6. Open or refresh an application form on Workable, Apple Jobs, Greenhouse, Lever, Ashby,
   SmartRecruiters, or Workday. The **Finish Form** button appears at the lower-right of an
   application route or a form with strong resume-and-contact evidence.
7. Review the page and click **Finish Form**. The extension makes one bounded autofill pass and then
   reports fields that still need you.

If the button is missing, confirm the extension is enabled, refresh the page, and check that the page
is an application form on one of the listed hiring systems. Chrome blocks extensions on some
protected browser pages. Ordinary sites such as Netflix deliberately receive no JobLens content
script and no **Finish Form** control. Supporting a custom career site requires a reviewed allowlist
addition; version 0.1.4 does not request access to every website.

## Safety boundary

The preview can fill supported text, select, and checkbox fields. It does not:

- submit an application or navigate through a multi-page application;
- upload a resume or other local file;
- enter passwords or solve a CAPTCHA;
- invent or autofill unconfirmed names, email addresses, phone numbers, or postal addresses;
- answer visa, sponsorship, work-authorization, demographic, salary, consent, or legal-declaration
  questions; or
- generate or attach a cover letter.

Always review every answer before submitting the form yourself. The control has been verified on a
public Workable application, but end-to-end execution across supported application systems has not
completed browser acceptance. The release must not be treated as an unrestricted autonomous product.

## Update or remove

For an update, download the newer release, unzip it, replace the previously loaded folder, and select
**Reload** on `chrome://extensions`. To remove the preview, select **Remove** on the same page.

One-click installation for general users requires a separate Chrome Web Store listing, privacy and
security review, store assets, and Google approval. That publication is not part of version 0.1.4.
