# Project Lumia Archaeology: Inside the Windows Phone keyboard
## A forensic inventory, interaction study, and independent engineering specification for Lumia Keyboard Reborn

**CRONCH Labs — Division of Lumia Archaeology**  
Research date: 26 December 2026  
Status: Completed comparative static keyboard study for the selected reference files, with complete whole-image verification of both Lumia 1020 and Lumia 950 factory FFUs. The reference archive preserves the verified original images byte-for-byte. Historical-device and emulator runtime behavior is not established solely by static inspection; physical-device regression testing of the independent implementation remains essential before release.

> **Independence statement:** Lumia Keyboard Reborn is a separate Android input method. The research below examines public stock firmware and Microsoft-authored reference documentation, reports measurements and component boundaries, and proposes original implementations. It does not distribute Microsoft code, compiled resources, dictionaries, recordings, fonts, binaries, or firmware payloads. No Microsoft firmware was flashed or executed during this static research. No undocumented prediction algorithm is asserted to be identical to Microsoft's.

## Abstract

The attraction of the original Lumia keyboard was not simply the square keys. It was the way a stable visual grid, forgiving touch recognition, contextual candidates, and editing controls reinforced one another. A user could develop a motor habit for a keyboard and then rely on it to handle near misses. This distinction is useful to an Android input-method developer: appearance should be version-specific while the input engine can continue to improve.

The study follows five core handset firmware generations (plus an additional high-resolution WP8.0 specimen): Windows Phone 7.8 on Lumia 900, Windows Phone 8.0 on Lumia 520, Windows Phone 8.1 on Lumia 930, Windows Phone 8.1 Update 2 on Lumia 640, and Windows 10 Mobile 1511 on Lumia 950. An additional reference is Microsoft's official 1709 development emulator, identified in the Windows SDK archive as 10.0.15254.1. That reference must not be confused with the factory 950 image, a later consumer OTA, desktop Windows 10 version 1709 (16299), or a custom ROM.

The technical method examines the actual OS containers and files. For the FFU generation, a virtual block reader maps writes declared in the FFU store into a virtual disk, validates its partition table, identifies MainOS, walks relevant NTFS directories and reads actual file payloads. The Windows Phone 7.8 specimen has an earlier image format and is handled separately. The experiment then compares component identifiers, byte counts, resource identifiers and data sizes, available configuration and setting labels, and static import/export relationships. Microsoft and Nokia user guides and historical engineering publications supply evidence about actual user-visible behavior. They are not substitutes for static inspection; static inspection is also not a substitute for running the OS.

The practical output is an architecture specification for an independent input engine: one immutable geometry model per displayed layout, probabilistic touch and gesture ranking, locally sourced lexical statistics, opt-in bounded context, explicit candidate actions, a cursor controller with controllable line steps, and asynchronous clipboard/screenshot interaction. Original icons, fonts, sounds, dictionary data, code, and algorithms remain project-owned. Modern Android features continue to work even when a classic presentation profile is selected.

## 1. Questions and evidence standards

There are several questions that sound alike but require quite different evidence.

1. **What was shipped?** A partition directory and a validated file payload establish the presence of a component in a particular firmware image.
2. **What does the component contain?** PE headers, resource directories, version information, and import tables establish static facts about the file. Reading a settings text resource can establish that a control or message was represented.
3. **What does the user see?** A genuine screenshot with a known version, orientation, language, app context, theme, and screen size can establish rendered visual traits for that combination.
4. **What happens when the user touches it?** A reproducible device or emulator test establishes runtime interaction. A manual or a first-party engineering description is a valuable documented expectation but does not establish that the specimen in a particular image was executed.
5. **How should another engineer implement it?** Functional observations and public research can guide an independently authored design. They do not expose Microsoft's complete implementation, training set, optimized model, or source code.

The report uses the following evidence categories:

| Label | Meaning |
|---|---|
| F | File evidence: data read from the actual selected firmware or official emulator image |
| R | Resource evidence: parsed internal resource table or settings data from a validated file |
| I | Static interface evidence: import/export or version information from the actual PE |
| D | Documented behavior: manufacturer documentation or first-party research description |
| V | Visual evidence: a specified published screenshot or schematic, measured as appropriate |
| P | Proposed independent implementation; not an original Microsoft behavior claim |
| U | Unverified; requires further evidence or runtime observation |

It is especially important not to convert a relative difference in compressed resource size into a functionality claim. An 8,192-byte module can contain entirely different data from another 8,192-byte module. A version change in a DLL does not establish that a key changed location. Seeing a text control's name does not tell us its default setting, whether the device enables it, or how the selection works. Likewise, finding local dictionaries does not prove that no network-assisted option existed in the old OS; finding an online module does not prove that every prediction used the network.

The research is confined to keyboard-related components. No exploitation, security modification, firmware installation, proprietary code reproduction, or unrelated inspection is needed for a keyboard study. Package hashes serve as reproducibility identifiers, not claims that all signatures were independently validated. A SHA-256 digest of evidence identifies the exact bytes observed; it does not certify that a mirror is an authorized software distributor.

## 2. Inventory and acquisition

The store variants, OS labels, and product codes are deliberately recorded instead of describing all Lumia 520s or all Lumia 950s as one identical specimen.

| Device | RM | Product code | OS/build | Container | MainOS/reference display |
|---|---|---|---|---|---|
| Lumia 900 | RM-823 | 059P3M7 | WP7.8 / 7.10.8858 | ZIP with ESCO/IMGFS | 480×800 class |
| Lumia 520 | RM-914 | 059R9Z8 | WP8.0 / 8.00.10211 | FFU | 480×800 |
| Lumia 930 | RM-1045 | 059V9B0 | WP8.1 / 8.10.12397 | FFU | 1080×1920 |
| Lumia 640 LTE | RM-1073 | 059X0B8 | WP8.1 U2 / 8.10.15148 | FFU | 720×1280 |
| Lumia 950 | RM-1104 | 059X4S8 | W10M 1511 / 10.0.10586 | FFU | 1440×2560 |
| Lumia 1020 | RM-875 | 059T665 | WP8 GDR2 / 8.00.10328 | FFU | 768×1280 |
| Microsoft SDK emulator | x86 | Development image | W10M 1709 / 15254 family | Official split CABs / dynamic VHD | Configurable emulated displays |

### 2.1 Exact input selection

The stock handset image names are:

- `RM823_059P3M7_2175.2905.8858.12480_012.zip`
- `RM914_1030.6409.1314.1001_RETAIL_eu_euro1_352_01_176794_prd_signed.ffu`
- `RM1045_02061.00066.14252.51003_RETAIL_prod_signed_1003_009673_000-GB.ffu`
- `RM1073_02177.00000.15184.36016_RETAIL_prod_signed_1004_022B79_ATT-US.ffu`
- `RM1104_1078.0053.10586.13169.13756.034EE9_retail_prod_signed.ffu`
- `RM875_3049.0000.1330.1000_RETAIL_eu_euro2_242_00_253122_prd_signed.ffu` (added 1020 GDR2 reference)

These were selected using LumiaDB. The core study is a comparison of these specimens, not an exhaustive comparison across every operator, locale, and maintenance revision. A separate experimental reference from Microsoft's SDK archive avoids mistaking a 2015 recovery image for a 2017 operating-system update. Microsoft lists Windows 10 Mobile 1709 as its final mobile release ([lifecycle documentation](https://learn.microsoft.com/en-us/lifecycle/announcements/windows-10-mobile-end-of-support)).

### 2.2 Traceable reading of a signed-format FFU

A raw Full Flash Update image is not necessarily an ordinary disk image with a partition header at byte zero. It describes the disk writes represented by the package. The parser first checks the security-header identifier, chunk-size information, image-header identifier, and versioned store header. It reads the declared write-descriptor table, checks its boundaries and block counts, and constructs a mapping from logical blocks to source-image block offsets. Unmapped blocks are treated according to the supported format, not by guessing the position of a file.

For each FFU studied, the supported store is version 1, with the measured payload length matching the declared source length. The primary GPT header passes its CRC check and its partition-entry table also passes its CRC. This is an integrity check of parsed structure, not a cryptographic attestation of Microsoft's signing certificates. After the MainOS partition is located by its recorded name, the NTFS boot signature and file system structures are checked before targeted data is read.

The advantage of a virtual reader is that it need not unpack the entire collection of partitions. The researcher can request the filesystem metadata and specific keyboard files in their actual storage locations. When a whole-file download is available, every previous source range can be hashed again locally. When a whole transfer is not complete, the report records the exact aligned HTTP range, confirms HTTP 206, verifies its declared start and end offsets and total identity, and hashes the returned bytes. These carefully bounded reads are actual firmware content, not a catalogue preview.

For NTFS inspection, relevant directories such as `Windows/System32`, its English resource directory, and `Programs/KeyboardCPL` are enumerated. Matching names are prioritized by subsystem. The file record supplies the size; the selected file's entire data stream is read and its returned length is checked. A selected PE is parsed without running it. A resource table is inspected by its types, resource identifiers, language identifiers, and recorded sizes; available string-table data can be categorized semantically without exporting the vendor's strings. These operations validate file-level evidence. They do not reveal a running process's call graph.

### 2.3 Reading the preceding ESCO/IMGFS generation

The Lumia 900 contains a different Windows Phone lineage, so it needs a different parser. Within its ZIP there is a boot ESCO container, whose decoded image contains an IMGFS volume. Its directory tables and selected compressed payloads were inspected in memory. The selected data includes keyboard control panel resources, localized resources, and a provisioning record. The first attempt at one file failed decompression by one byte and was deliberately not classified as validated. A later explicitly bounded XPRESS-Huffman decoder re-read the same package and resolved the mismatch, validating all six selected files, including the suggestion bar. This is basic forensic hygiene: a plausible filename does not convert an invalid byte stream into a successful extraction.

The 900 archive was completely downloaded, its ZIP CRC checks passed, and SHA-256 of the complete archive was calculated. The exact image offset and the individual selected payload hashes are retained in the quantitative appendix. The distinction between an IMGFS module directory record and a reconstructed executable is particularly relevant here. A module directory's recorded size must not automatically be compared with an NTFS PE file size as though the two represented an identical storage format.

## 3. Windows Phone 7.8: the original touch-first design

The Lumia 900 reference anchors the earliest tested classic presentation. Its OS label is 7.10.8858. Windows Phone 7.0 and 7.5 modes in an Android recreation should not be described as directly verified firmware versions merely because they share a design heritage. This specimen is 7.8.

### 3.1 File-level evidence

The complete ZIP measures 366,053,907 bytes; its SHA-256 is `a2c67382202f7f4cf4178b5c59a35c9202f3728e58ce41accb865f85fe159ac9`. It includes `RM823_12480_prod_245_03_boot.esco`, with SHA-256 `6e654a4a6e7a9600e25e92371cedb71d4dfa9df7b3f34b68875df7486`. Its decoded boot image measures 343,843,840 bytes. The inspected IMGFS directory is at offset `0x1697400`, with 512-byte directory blocks and XPH-compressed file data.

Forty-six keyboard-related directory records were identified. Among twenty-five dictionary file names are eighteen substantive entries and seven extremely small 28-byte entries. The latter may be placeholders or other minimal records; they should not be counted as full dictionaries. The selected US English dictionary record, `dictionary.0409.dat`, is 12,986,742 bytes. This confirms locale-separated lexical data on the specimen, not the number of unique words stored or a particular compression format.

The control panel has a conventional module and a localized MUI. The selected `keyboardcplres.dll` is 17,880 bytes, ARM architecture recorded as PE machine 0x1c2, and has two entries in its raw-data resource category. Its English-US resource module, `keyboardcplres.dll.0409.mui`, is 13,784 bytes and contains eighteen string-table blocks. The XML settings provisioning record has the expected root and task/icon structure. The selected TouchInput provisioning XML also decodes and validates. This is more specific than simply locating a file name: the actual decoded structure and resource type were checked.

Directory records exist for `SuggestionsBar.dll`, `OnlineSuggestionsDS.dll`, and two candidate/dictionary-related sound names. The bounded follow-up successfully decoded and validated the suggestion-bar logical file (99,800 bytes) and the US English dictionary (12,986,742 bytes). The decoded English-US settings MUI contains 107 nonempty strings; semantic categories confirm language selection, correction, capitalization, double-space punctuation, dictionaries and reset actions, suggestion presentation, spacing and privacy-related wording. No gesture-specific label was found by this classifier, consistent with not making an original shape-writing claim. The online-named module is a useful reminder not to conflate this historical system's networking choices with the Android project's offline requirement. Neither the original sounds nor any dictionary data was exported.

### 3.2 User-visible behavior

The 2013 Nokia Lumia 900 manual documents a conventional typing grid with a separate numbers/symbols control, smiley access, language switching when multiple keyboard languages are available, shift, space, enter, and backspace. It also documents a candidate bar that could indicate a proposed replacement, offer alternatives after a correction, and explicitly add words to the user's lexicon. The language selector changed both the visible layout and the lexical context; it was not merely a label.

These are documented functions rather than measured firmware timing. The original layout varied with application/input context and installed languages. A practical independent recreation should therefore have profiles for normal text, number fields, URLs, email addresses, and multiline entry instead of applying one fixed rectangle arrangement to every editor. It should not put the W10M cursor nub into the historically labelled 7.8 profile by default; the nub is separately available in modern modes or as a deliberate convenience.

The early design should keep the visual interaction vocabulary economical: mostly square key faces, simple light/dark themes, a narrow visual gap, no physical raised-key bevel, and restrained candidate highlighting. The observable key symbols and conventional text labels may be rendered from original vector paths and the device's fonts, not copied graphics. The manufacturer manual's diagrams are a layout reference, not a source of exact pixel coordinates or Microsoft artwork to embed.

### 3.3 Implementation acceptance criterion

Select the 7.8 profile in Lumia Keyboard Reborn. With one language, show an English layout and no redundant language-only switch if the selected layout is intended to mimic the manual's one-language state. With two, provide a convenient language action in the era-appropriate bottom row. Keep dictionary and suggestions local. Handle a misspelling by exposing candidates rather than silently discarding the literal text. Preserve the user's manual-choice default even though the old OS had automatic correction behavior. An opt-in automatic correction setting may emulate the observable action without inheriting the old code.

The historic distinction should never disable core CRONCH capabilities globally. If a user enables gesture typing while choosing this visual profile, the application may keep using its modern decoder, clearly documenting that the resulting appearance is historic but the gesture feature is an enhancement.

## 4. Windows Phone 8.0: Word Flow before shape writing

The Lumia 520 specimen provides the early NTFS/FFU reference with OS build label 8.00.10211. One historical misconception is worth correcting: Word Flow was a name for the keyboard prediction system in the original Windows Phone 8, before its famous continuous-path typing feature arrived in 8.1. The presence of the Word Flow name in an 8.0 article should not by itself be interpreted as proof of swipe support.

### 4.1 File-level evidence

The selected FFU is 1,320,943,616 bytes. Its complete file SHA-256 is `06dab6f2523dd20025d5798c055ff13c143ef3e47666bd4ba24cd99d2adbfa86`; all 25 earlier selective source ranges match the full file. The mapped store uses 131,072-byte flash blocks and a validated GPT. MainOS contains `SuggestionsBar.dll` (110,592 bytes), `SuggestionsBarAssets480x800.dll` (8,192 bytes), `EmoticonAssets.dll` (2,134,016 bytes), a US English dictionary record (20,447,778 bytes), and a keyboard control panel directory. Actual selected DLL bytes, not just listings, were SHA-256 hashed. The actual resource data in the suggestion asset is divided into `CONSTANTS.UIX` (1,080 bytes) and `_DATATABLE.UIB` (1,268 bytes) as recorded in its resource directory.

The emoticon library's raw-data table has 2,452 resource entries. It is improper to call these 2,452 distinct emojis. A single symbol may have multiple assets, sizes, states, or other entries. The 2013 handset should also not be assigned the semantics of contemporary Unicode emoji sequences simply because it includes an emoticon library. The Android project's Unicode/CLDR-based categories and mappings are its own implementation and can be substantially wider.

The actual English-US localized control panel module under Programs/KeyboardCPL/en-us is 7,168 bytes and contains 141 nonempty string resources; categories verify suggestions, capitalization, correction, sentence-ending double space, dictionary and reset, layout and spacing, and privacy-related wording. The selected 480×800 settings asset also contains two valid 43×43 PNG resource entries, light/dark versions of an add-control icon, as confirmed by PNG IHDR fields. These are not the key geometry, and neither icon was retained. The settings directory names cover fifty locale tags; localized settings are not proof of equal engine coverage for every language.

The 480×800 bucket is compelling evidence of size-specific resources for the suggestions presentation. It does not establish the height of a letter key, which depends on the whole layout configuration. It is reasonable to separate the strip presentation from the overall gesture decoder in the Android implementation, as distinct static components justify investigating those responsibilities individually.

### 4.2 First-party description of the prediction system

The feature's program manager published [The secrets of the Windows Phone 8 keyboard](https://blogs.windows.com/windowsexperience/2012/12/06/the-secrets-of-the-windows-phone-8-keyboard/) in December 2012. It identifies Word Flow as the successor to Windows Phone 7.5 Quick Correct. The published system used lexical frequency data relevant to mobile writing, trigram context, dynamically adjusted invisible touch targets, and a personal dictionary stored on the device. The team described processing billions of source words and choosing around 600,000 words and phrases to fit a handset. Those are historical Microsoft figures, not results obtained from parsing our dictionary sample or a new benchmark.

This is direct engineering evidence, and it explains much of the feel people remember. A keyboard does not have to change its visible rectangles to become more forgiving. Suppose two nearby characters share a boundary. The intended word prefix may make one much more likely than its neighbor. The touch system can make a better decision while the display remains stable. The user gains accuracy without having to chase moving keys. That is an architectural principle worth carrying forward.

The original system's public description also establishes contextual ranking across preceding words. Therefore an Android implementation that ranks only by the frequency of a single candidate is a good baseline but an incomplete approximation of Word Flow's stated capabilities. A modern implementation should rank context, tap proximity, spelling, user preferences, and exact prefixes with separate, bounded contributions. None of this requires using Microsoft's data or undocumented coefficients.

### 4.3 Visual and interaction reference

The 2013 Nokia Lumia 520 manual, page 32, labels a four-row keyboard diagram. The top row consists of ten approximately equal letter positions. The second row is centered and inset. The third row has wide editing controls on both sides. The bottom row contains the number/symbol toggle, language selector when applicable, smiley control, a long spacebar, punctuation, and enter. The diagram uses guide colors to distinguish controls from letters; those diagram colors should not be reproduced as an assertion about the original runtime theme.

The manual also documents case switching, accented characters through a sustained touch, punctuation via the symbols layer, and a double-space convenience. A useful functional feature of the symbols control is that a user can hold it, slide toward one target, and release, instead of entering a persistent symbols layer. Implement it as a temporary touch mode with rollback on cancel. It saves at least one interaction when entering a single numeral.

In the 8.0 presentation, use a stable strip candidate model and visually distinguish the literal candidate from an optional correction. Keep the same button hit geometry that the user sees when the locale switches. A field-level input policy must determine whether to expose auto-correction, emoji, URL shortcuts, numbers, or language switching. This policy should be independent of the selected vintage.

## 5. Windows Phone 8.1: shape-writing becomes a product feature

The Lumia 930 specimen, 8.10.12397, is the tested generation associated with the introduction of continuous-path Word Flow typing. The complete file is 1,757,544,448 bytes and was hashed; its prior sixteen selective source ranges were later matched against full-file bytes. The complete-file SHA-256 is `2088136a624e62a31f5c3260f5996254ad9ead6c7514ee3157f718d137a10e3e`.

### 5.1 New static components

The sampled MainOS includes `SuggestionsBar.dll` (151,552 bytes), `SuggestionsBarRT.dll` (126,976 bytes), `TextInputFramework.dll` (118,784 bytes), `Windows.UI.Core.TextInput.dll` (65,536 bytes), and `EmojiDS.dll` (36,864 bytes). The project can distinguish these file payloads by their SHA-256 values; equal or similar names should not be interpreted as code identity across builds. The names and interfaces suggest separate layers for text input, UI/runtime integration, prediction presentation and emoji-related data access. This is an architectural inference unless backed by direct imports or documented interfaces.

The 1080×1920 suggestion resource DLL is 8,192 bytes, with the UIX and UIB resource data entries respectively 1,596 and 217 bytes. In the separately examined keyboard control panel directory the following actual entries were identified: `KeyboardCPL2.exe` (81,920 bytes), `KeyboardCPL2dll.dll` (77,824 bytes), `KeyboardCPL2Assets1080x1920.dll` (8,192 bytes), and `DLMNotification.exe` (32,768 bytes). The last name establishes the presence of a notification-related executable in this settings directory, not its complete purpose or protocol.

The actual English-US localized control panel resource has 181 nonempty string-table entries. Rather than redistribute the vendor's text, the analysis categorized relevant labels and retained resource identifiers. Among them are case capitalization, correction, sentence-ending double space, gesture typing, word suggestions, emoji, learned dictionary/reset actions, keyboard layout, spacing, and privacy-related notices. For example, local identifiers 10002, 10004 and 10007 correspond to case, correction, and double-space features in this sampled resource; gesture-related identifiers include 9985, 10317, 10318 and 10700. These observations are backed by the parsed MUI byte stream, not merely a title read from the catalogue. They establish represented interface concepts, not the enabled state of a particular phone.

### 5.2 What first-party evidence says about gesture typing

Microsoft's [Word Flow engineering story](https://www.microsoft.com/en-us/research/blog/microsoft-brings-worlds-fastest-texting-windows-phone-8-1/) describes a research collaboration around motor memory, continuous path recognition and decoding ambiguous input. The article also discusses a research prototype with grouped keys, which must not be confused with the product's familiar 26-letter visual grid. The record-setting prototype and the shipped implementation share a research lineage, but a demonstration benchmark is not a measured result for every user, language or handset.

The [Microsoft Devices article](https://blogs.windows.com/devices/2014/05/09/worlds-fastest-texting-word-flow/) describes and shows the product behavior: a continuous trace through the normal keyboard, then suggestions and predictions above it. Context participates in the interpretation of mis-taps and inaccurate swipes. The updated lexical coverage also included names from the original phone's contact integration. For privacy and strict offline operation, a new Android project should not silently import contacts: use a dedicated opt-in local dictionary instead.

### 5.3 Measured visual reference

The May 9, 2014 Microsoft article contains an actual rendered landscape image of the Word Flow keyboard ([original published screenshot](https://winblogs.thesourcemediaassets.com/sites/43/2014/05/Word-Flow_01.jpg)). The retrospective study inspected its image directly. The following are approximate image-space measurements from the 650×390 presentation, not an extraction of Microsoft's layout constants and not a Dp specification for every device.

| Observable quantity | Measured approximately in image | Normalized to available keyboard width |
|---|---:|---:|
| Keyboard left and right | x 59 to 589 | active width 530 |
| Top letter pitch | 53 px | 0.100 W |
| Individual top letter face | 49–50 px | 0.092–0.094 W |
| Horizontal gap | 4–5 px | 0.008–0.009 W |
| Letter-row pitch | 52 px | 0.098 W |
| Letter face height | 47–48 px | 0.089–0.091 W |
| Home-row stagger | about 28 px | 0.053 W |
| Wide left/right editing keys | about 76–77 px | 0.145 W |
| Suggestion region | about 57 px tall | 0.108 W |
| Bottom spacebar | about 155 px | 0.292 W |

The arithmetic is enough to seed a normalized independent layout, provided it is represented as this particular landscape observation. The bottom row in the screenshot is ordered number/symbol toggle, language, smiley, space, comma, period, and enter. It presents no W10M cursor nub. The active grid is narrower than the whole image because landscape app and navigation controls are placed outside the keyboard. The measured width is therefore 530 pixels, not 650.

The screenshot's visual choices are also measurable without copying an asset: rectangular dark key faces, fine dark gutters, white legible text, and a colored continuous gesture trace above the key faces. There is no evidence from this image alone that a particular line width or color is invariant under themes. The recreation can use its own accent highlight and original draw calls. The reference is a functional visual measurement, not a template to embed or a claim of exact art.

### 5.4 Interaction details

Microsoft's July 2014 typing guidance and October 2014 Word Flow tips describe an emoji recommendation path alongside ordinary text candidates, long-press punctuation, and the ability to case-transform selected text. A sustained press on period exposes other punctuation. Language selection changes the underlying layout and suggestion context. A completed swipe provides spacing for the next word, which is important in our project: an explicit tap of space immediately after an automatic trailing space should not generate two spaces.

The WP8.1 manual illustrates the language and smiley keys before the spacebar; it also documents an optional comma key associated with multiple-language configurations. That variation matters more than visual imitation based on one screenshot. A user who enables two languages may legitimately see a different bottom-row arrangement from a user typing with only English. Render layout variants from capabilities and input type rather than hardcoding all keys into every field.

## 6. Windows Phone 8.1 Update 2: preserve evidence, avoid invented differences

The Lumia 640 LTE specimen, 8.10.15148, provides a separate and later build at 720×1280. It should remain a distinct reference profile even if many observable keyboard behaviors match the earlier 8.1 generation.

### 6.1 Concrete comparison

The source FFU total is 1,870,004,224 bytes. It was completely downloaded and cross-checked against all 24 previously selected source ranges; all matched. The complete SHA-256 is `8042ce70d08963b485a68da90981d312f0ad0eed2e39c85854dd5de07d63e3e4`. The MainOS sample contains a similarly named suggestion bar (151,552 bytes) but the independently recorded SHA-256 differs from the 930. The resource bucket is now `SuggestionsBarAssets720x1280.dll` (8,192 bytes), with UIX 1,657 bytes and UIB 217 bytes. The identity of a distinct resource file is verified. That is not proof that a different algorithm is used or that a universal dimension changed; screen size also differs.

Other sampled modules differ:

| Component | Lumia 930 | Lumia 640 U2 |
|---|---:|---:|
| SuggestionsBar | 151,552 B | 151,552 B |
| SuggestionsBarRT | 126,976 B | 122,880 B |
| TextInputFramework | 118,784 B | 114,688 B |
| Windows.UI.Core.TextInput | 65,536 B | 61,440 B |
| EmojiDS | 36,864 B | 32,768 B |
| KeyboardCPL2.exe | 81,920 B | 90,112 B |
| KeyboardCPL2dll.dll | 77,824 B | 98,304 B |
| English-US settings MUI | 8,704 B | 9,728 B |

An actual inner-resource hash comparison reveals three of the five shared SuggestionsBar resource entries are byte-identical between the two: the 1,578-byte styles, the 9,312-byte bar, and the 1,850-byte candidate model. The 4,078-byte suggestion-items and 15,113-byte data table are same-sized but different internally. This supports sharing many visual defaults across WP8.1 and U2; not even this strong evidence proves the complete rendered keyboard is identical.

The English-US keyboard settings MUI has 193 nonempty strings compared with 181 on the 930. Their semantic-category results overlap substantially: suggestion, correction, capitalization, double-space, gesture, learning/reset and layout references recur. Extra identifiers in the later localized resource include 11002 in the suggestion category and 11007 in the emoji category. This is meaningful evidence of additional represented text. It is not yet enough to establish an exclusive U2 feature or a new emoji layout.

The sampled 640 includes a dictionary record `dictionary.0409.dat` of 3,733,100 bytes. Earlier draft wording should not imply that later dictionary data was altogether unobserved. The U2 specimen directly contains this US English record. Its size is not a proxy for vocabulary count or quality relative to the larger 8.0 file. Container/compression and division of lexical resources may differ.

### 6.2 Documented interaction comparison

The manufacturer manual explicitly identifies itself as Windows Phone 8.1 Update 2. Its keyboard section around pages 43–45 illustrates the same broad fourth-row roles as the 8.1 manual: a symbols access key, language and smiley controls when relevant, space, punctuation and return; continuous-path typing; optional comma; selection and editing controls. Its shape-writing illustration also shows a colored trace. This supports continuity in the product experience, despite the file-level differences.

For the independent app a separate U2 theme identifier and provenance marker are justified. A visually different key gap, glyph, toolbar spacing or movement speed must be justified by a direct U2 render/reference, not simply fabricated to make two modes look different. If the reference images used for a comparison are indistinguishable in a particular editor, the independent profiles can share values. Era specificity is about faithful behavior, not artificial differentiation.

## 7. Windows 10 Mobile 1511: the cursor controller enters the visual grid

The Lumia 950 FFU is the factory-generation 10.0.10586 reference. It predates the 1709 OS. The latter can run on this handset after supported updates, but the installed OS version after an update is not the same as the original recovery package.

### 7.1 Actual file evidence

The source FFU total is 2,996,961,280 bytes. Embedded PE file-version records from the actual TextInputFramework and Windows.UI.Core.TextInput DLLs report 10.0.10586.318, providing a more specific serviced-component version than the catalogue’s 10586 family label. Selected MainOS modules include `TextInputFramework.dll` (245,760 bytes), `Windows.UI.Core.TextInput.dll` (135,168 bytes), `EmojiDS.dll` (36,864 bytes), `SuggestionsBarRT.dll` (126,976 bytes), and `SuggestionsBar.dll` (139,264 bytes). The suggestion asset DLL `SuggestionsBarAssets1440x2560.dll` is 12,288 bytes, with UIX 3,575 bytes and UIB 217 bytes. Notably the UIX data in this chosen bucket is considerably larger than earlier surveyed buckets. We can report the resource delta but cannot attribute it to exact new geometry or a particular new algorithm.

Two different control-panel resource representations are present: `KeyboardCPL2Res.dll` (36,864 bytes) and a `KeyboardCPL2Res.pri` record (763,856 bytes). The separate Windows resource index is evidence that a resource representation changed or expanded. The filename does not prove what every entry represents. A PRI file can contain structured resources and references that require specialized parsing. Unless its content is actually decoded, the report must label its interpretation appropriately.

### 7.2 Visible interaction

The contemporaneous Microsoft Lumia 950 manual demonstrates a cursor control located near the left side of the lower typing area. It is shown at the junction between neighboring keys, rather than a large dedicated row that consumes typing space. It is different from the ordinary touch-selection handle drawn inside the text field. The user touches and drags a control on the keyboard; direction corresponds to movement of the insertion point by character or line. This observable functionality is exactly the type of reference that can guide the new Android cursor controller.

The 2015 manual's introductory keyboard diagram displays the top ten letter positions, a staggered middle row, the shift and backspace roles in the third row, and a bottom row with symbols, smiley, comma, space, and enter. Its diagrams also show the controller and discuss language-dependent variations. It is not an actual pixel-perfect screenshot. Microsoft's keyboard demonstration in its January 2015 Windows 10 briefing also shows the direction toward one-handed positioning and a more flexible keyboard surface. Those documented capabilities match the independent app's existing one-handed and separate visual styles, but no source demonstrates that every possible device enabled the same arrangement.

The purpose of the cursor controller is editing accuracy rather than speed alone. If a controller skips a displayed line, its behavior is wrong for the user even if it is responsive. The version-specific look of the ring, arrow cues and placement should be distinct from the Android editor interaction policy. Keep an independent renderer, a cursor-step state machine, and a host-aware text editor adapter. The angle of a user's motion can inform feedback; the editor alone determines where there is a valid text insertion point.

### 7.3 A note on visual version labels

Call the original 950 baseline W10M (1511 / 10586). Keep W10M (1709 / 15254) distinct. A source image from 10586 should never be relabelled 1709 after an update article is found. Confirmed differences require two comparable references. The two themes may share key geometry in places if supported by the observations; distinct labels do not obligate a visual difference unsupported by evidence. The current Android project can keep its modern, Material and 2026 modes entirely independent of those historic labels.

## 8. Windows 10 Mobile 1709: obtaining and reading a genuine later reference

The original Lumia 950 recovery image does not contain the 1709 OS. The preferred answer was to locate an authentic later package, rather than install or invent a modified FFU. The official [Microsoft Windows SDK archive](https://learn.microsoft.com/en-gb/windows/apps/windows-sdk/downloads-archive) provides a separate Fall Creators Update emulator identified as Windows 10 Mobile 10.0.15254.1. The archive's documented download redirects to Microsoft's own download service. That service supplied the executable bootstrapper, the MSI package and its external cabinet files.

The bootstrapper was not executed, and the historical emulator installer was not installed; Microsoft itself warns about unsupported legacy installers. Instead, its embedded cabinet was read statically. The installer contains a Burn manifest identifying the individual downloadable CABs, their lengths and SHA-1 hashes. The manifest's external MSI contains the media and large-file fragment tables. Those tables define the sequence of fragments of a single `flash.vhd` image, and they resolve to twenty-eight nonempty external cabinets. The research downloaded these cabinets from the same Microsoft host and verified each actual length and SHA-1 against the bootstrapper's recorded data. The bootstrapper's independently calculated SHA-256 and the MSI SHA-1 are recorded in the appendix. A hash match to a bundle manifest obtained directly from Microsoft is useful provenance; this procedure does not purport to replace independent signature verification.

This is an official emulator reference, **not** an ARM handset OTA CAB set. It avoids unverified patched ROMs. The x86 emulator has a different processor architecture, and the SDK's configurable virtual displays are different from the panel and firmware of a physical Lumia 950. Any comparison across implementations must account for architecture and SKU. A difference in an executable's size is affected by CPU architecture, instruction encodings, linker configuration, and signs of servicing; it cannot establish changed functionality by itself.

### 8.1 Static VHD inspection

The MSI fragment mapping was parsed without running the install custom actions. An ordered virtual byte reader uses this mapping to read the selected data directly from the hash-verified CAB fragments. The footer and dynamic disk header of the resulting VHD both have valid internal checksums. The image reports a 42,949,672,960-byte virtual disk, a 2,885,103,616-byte physical sparse-image representation (whole encoded VHD SHA-256 `451d2fba22c097397ac20e7e0b7ea96f0398e0eeaba318b169e5cd4a1c5c161d`, all 28 cabinets matched the official manifest) and 2,097,152-byte virtual blocks with a block-allocation table of 20,480 entries. These values are distinct from the compressed cabinets' aggregate transfer size.

Unlike the Lumia FFU images, the development VHD has an MBR and an extended-partition chain. The reader verified the MBR/EBR signatures, selected the logical NTFS volume at LBA 88,193, and verified that its filesystem contains the Windows/System32 path. That is the emulator's MainOS-equivalent Windows partition. No other partition contents were examined beyond what was needed to locate this volume.

A particularly important difference is the storage of files under this NTFS generation. Many files are Windows Overlay Filter (WOF) compact files. Treating their ordinary unnamed NTFS data stream as an executable returns sparse zeros rather than the logical file payload. The first pass detected this because seemingly valid DLL directory entries produced no PE DOS header. It would have been wrong to report those zeros as the Microsoft file hash.

The correct path is to identify the WOF reparse data, validate the selected compression format, read the actual `WofCompressedData` alternate stream and decode it according to the public XPRESS compression format. This image's selected files declare the file provider and XPRESS4K algorithm. Every 4 KiB chunk is read within its own offset-table bounds. The expected decompressed length is enforced, uncompressed chunks are handled explicitly, and an oversized or malformed match is rejected. The result is a logical payload read in memory, not an executable extracted for distribution. The compressed stream and the logical payload are hashed separately; this distinction is necessary to compare a WOF-stored x86 emulator file with an ordinary NTFS ARM phone file. The decoder successfully restored `MZ` and PE headers, the PRI signature, and consistent resource directory data.

The successful keyboard file pass inspected twenty-two selected logical payloads, and all twenty-two decoded and passed the length checks. The PE resource structures were parseable. In particular, the embedded file-version records for `TextInputFramework.dll`, `Windows.UI.Core.TextInput.dll`, and `EmojiDS.dll` report 10.0.15254.1. This is direct file-content proof of the later build family, rather than merely the name on the SDK page.

### 8.2 What was new or different in the 1709 specimen?

The x86 emulator contains a `KeyboardSettingsHandlers.dll` (245,760 bytes) which was not found among the stock 10586 sample's initial keyboard-name matches. It contains six suggestion resource buckets: 480×800, 540×960, 720×1280, 768×1280, 1080×1920, and 1440×2560. Each of the six suggestion-asset DLLs is 12,288 bytes. For all six actual inner resources, the compiled UIX resource measures 3,575 bytes and the compiled UIB resource measures 217 bytes. Their inner hashes show that the six UIX payloads are distinct, while the 217-byte UIB data is identical across buckets. This is much stronger evidence than an equal file-size comparison: it demonstrates which inner data varies with the bucket and which is shared in this specimen.

The corresponding keyboard settings asset family also has six display buckets. Four have a 1,551-byte UIX resource, two have 1,547 bytes, and all six share a byte-identical 203-byte UIB resource. This is a different resource family from the suggestion bar. It reinforces the need to distinguish separate visual/configuration modules rather than treating every resource containing the word “keyboard” as the actual key grid.

Within the suggestion-bar executable's resource directory, five named entries represent styling, suggestion items, the overall suggestion bar, candidate-model presentation, and an associated data table. Those are actual resource identifiers and resource hashes, not a hypothetical rendering architecture. They provide independent evidence for separating presentation responsibilities. It does not follow that their compiled contents implement exactly the same visual hierarchy as our Kotlin classes.

The keyboard control-panel executable contains named resource entries for adding keyboards, advanced settings, a control panel, a directory/selector, a flip-related view, separate Chinese/Japanese/Korean IME settings views, strings, styles, and a shared data table. The names of these individual entries are evidence of structured locales/settings interfaces, not permission to replicate vendor resources. Independent multilingual design requires language-specific writing behavior, not only translating the settings screen.

The PRI file is 732,352 bytes, begins with the `mrm_pri2` identifier, and its recorded header length matches the logical file size. Scanning its printable runs reveals section markers including data-item, decision-information, hierarchical schema, description and resource-map identifiers. An exploratory semantic scan also finds references related to suggestions, correction, casing, gesture typing, cursor control, emoji, languages, punctuation and privacy. The pattern-count results are included as exploratory evidence, not a complete decoded PRI map. These observations are stronger than filename presence but weaker than a properly resolved resource-key and locale mapping.

### 8.3 Cross-architecture caution and design conclusion

The later framework executable is 413,400 bytes versus 245,760 in the selected ARM 10586 specimen; the core text input module is 369,152 versus 135,168. Different architecture and servicing make direct binary-size ratios a poor approximation of how much new code exists. The 1709 import table for the framework includes CoreUIComponents and CoreMessaging among other system interfaces. The existence of those module dependencies is direct static evidence; their role in the keyboard's particular production code path is an inference that would require additional execution tracing.

An actual cross-reference comparison of the 1440×2560 resource payloads was completed. The 10586 and 15254.1 suggestion constants are both 3,575 bytes and the associated data tables are both 217 bytes, but each inner SHA-256 differs. The settings constants and data tables are also equal-sized (1,551 and 203 bytes) and different by hash. All five bar UIX/UIB resource hashes differ across these builds; items have 4,110 versus 4,030 bytes, bar markup 9,340 versus 9,316, candidate model 1,935 on both, and data table 15,114 versus 15,080. These are actual compiled resource differences; they still do not establish a specific visible key width, especially across ARM and x86.

A reasonable implementation decision is to label the two W10M profiles accurately, share visual defaults where the historical evidence supports commonality, and reserve overrides for verified differences. The original Android modern profile has no obligation to follow the historical limits. A user can keep an image clipboard, offline transcription, and a contextual prediction engine in the older visual style. Conversely, a research paper should not claim that convenient modern additions came from a Microsoft DLL merely because they look natural beside the original keys.

## 9. Synthesis: the architectural separation that matters

A keyboard is a real-time system with a slow-changing language model and a fast-changing interaction state. Users cannot see the conditional probability of a completed sentence. They can see whether a button lights up immediately, whether a line of text is skipped, or whether candidate choices remain stable. Improving the language model without protecting those visible interactions may produce a statistically stronger system that feels worse.

The evidence supports a broadly layered picture: input events arrive from the touchscreen; layout and text-input framework components establish context; lexical data and prediction produce candidates; the suggestion-bar presentation displays them; a selected action modifies the editor; settings and language resources configure the behavior. In the Windows Phone 7.8 specimen, the names and directories are relatively compact; the later samples show additional modules and resource families. The actual static imports provide further evidence about dependencies, but this conceptual diagram is a high-level functional synthesis, not a reverse-produced call graph.

A distinct responsibility for each layer is helpful in Android:

```text
Editor connection / capabilities
             |
      Field context snapshot
             |
        Touch dispatcher ----> cursor or panel interaction
             |
       Geometry snapshot
         /           \
     Tap decode    Gesture decode
         \           /
         Candidate generator
                  |
         Lexicon + context ranking
                  |
        Presentation / suggestion strip
                  |
       Explicit editor transaction
                  |
      Optional bounded local learning
```

An editor session owns the composing text and connection. The keyboard layout owns rectangles, icons, key actions and row information. The engine owns the actual candidate scores. A theme owns colors, type scale, line widths, shadows and optional gradients. The input dispatcher owns active pointers and gesture capture. The editor adapter owns semantic commits, deletion, selection and navigation. The suggestion panel owns ordering and the presentation of those results, but it does not inject text by itself. The clipboard and voice modules own their respective opt-in capabilities. Keeping these boundaries narrow improves testability, because a predictive ranking change can be evaluated without also changing button rendering.

A robust release cannot be built around a single integer such as “likeness: 94%.” Each aspect needs a measurement that captures what users experience. A visual profile may score well against a normalized key rectangle test and still scroll differently. A synthetic swipe benchmark may improve candidate top-three accuracy while the first candidate becomes less useful. A good keyboard should be judged in a test matrix, not a single popularity claim.

## 10. Independent visual implementation across eras

This section specifies an independently authored Android layout design inspired by the documented observations. It is not a list of extracted Microsoft constants.

### 10.1 Normalize against the active width

Let the active keyboard area have width W, after one-handed anchoring, left/right margins, and display safe-area decisions. Letter pitch can be represented as W divided by ten for a conventional English top row. Let the independently chosen gap be g, which can be relative to W but subject to practical minimum and maximum display density rules. A letter face occupies pitch minus gap. A home-row inset of approximately half a pitch is consistent with the 8.1 observed screenshots. The third row takes seven letter positions plus two wider editing surfaces. Bottom-row roles allocate variable widths depending on editor and language capability.

The dimensionless coordinate system should be implemented independently of the pixel matrix. The resource evidence tells us that Microsoft provided different resource buckets, not that our Android renderer should embed separate raster images for every screen. A normalized layout can achieve the same functional alignment without storing copied graphics. When the user enters one-handed mode, translate and scale the layout and hit areas together. When the keyboard enters split mode, generate two disjoint valid regions instead of scaling one monolithic rectangle.

A key layout must specify at least six properties: stable identity, base action, held/alternate action, visible label/icon, visible rectangle and interactive target. The visual rectangle does not need to equal the hit target. Keep a separate immutable snapshot of geometry used for hit testing. It should be rebuilt only when orientation, style, language, keyboard mode, viewport, or a relevant editor capability changes. A touch stream must be associated with the same geometry revision from press to release.

### 10.2 Portrait reference and tolerances

A further useful first-party rendered crop appears in Microsoft's September 7, 2015 Word Flow tips. The [add-word image](https://winblogs.thesourcemediaassets.com/sites/43/2015/09/Add-word.jpg), a 720×650 crop, depicts the familiar four rows in a dark theme. Approximate observations:

| Quantity | Pixels | Relative width |
|---|---:|---:|
| Keyboard width | 720 | 1.000 W |
| Top-row letter pitch | 72 | 0.100 W |
| Letter-face width | 62 | 0.086 W |
| Horizontal gap | 10 | 0.014 W |
| Row pitch | 110 | 0.153 W |
| Letter-face height | 100 | 0.139 W |
| Home-row inset | 36 | 0.050 W |
| Wide function-key face | 98 | 0.136 W |
| Candidate strip height | approximately 98 | 0.136 W |
| Spacebar face in shown bottom row | 278 | 0.386 W |

The top row is the expected QWERTY order. The fourth row in this crop has the symbol toggle, language, smiley, space, period, and return. The comma is absent in this particular configuration; the earlier landscape crop includes one. The manufacturer documentation also describes this variation. The two sources should not be averaged together into a fake universal pixel layout. Make separate portrait/landscape defaults and test the appropriate field/language configuration.

The same article's [symbols image](https://winblogs.thesourcemediaassets.com/sites/43/2015/09/Fractions.jpg) is an actual rendered reference of the symbol layer. It displays numbers on the first row and common literal symbols on the second, an alternate-sheet action and punctuation on the third, and a bottom row that returns to letters, switches language, accesses smileys, provides space/comma/period, and enters a new line. Holding a number can offer related fractions. These are generic character choices and functional arrangements, not copied icon artwork. The independent panel may include more Unicode choices than the historical image. A regression should verify the alternate-sheet action, long-press release and return-to-letters behavior rather than force every language to share these exact displayed symbols.

Treat these measurements as seeds with tolerances: first confirm the reference version, mode and orientation, then constrain the major proportions to roughly the observed relationship. A reasonable original test spec could use tolerances around 1–2% of keyboard width for row edges and around 2–3% for strip/row heights until a side-by-side sample is available. The measured visual result is separate from Android touch accessibility rules; a renderer may expand interactive targets while retaining the intended visible dimensions.

### 10.3 Proposed profile table

| Presentation profile | Behavior informed by evidence | Android implementation choice |
|---|---|---|
| WP7.8 | Classic four-row, conditional language selector, candidate/dictionary interaction | Square queue of original key faces; compact strip; no historical-nub claim |
| WP8.0 | Classic presentation, smarter contextual touch targets | Similar geometry, weighted nearby-letter interpretation, language-aware candidates; do not claim original swipe |
| WP8.1 | Trace-driven continuous-word gesture, contextual suggestions, emoji recommendation | Authentic-looking flat four-row layout with narrow gutters, visible trace, one-space transaction; optional punctuation variants |
| WP8.1 Update 2 | Strongly related visual and gesture behavior with a different static component/resource build | Separate theme identifier; share verified common geometry where no measured delta exists |
| W10M 1511 | Cursor controller, responsive resource bucket, broader settings layers | Controller near the left-lower key junction; direction cue; single editor step per action; support one-handed |
| W10M 1709 | Official later resource/interface reference with multiple display variants | Separate build label and controlled override fields; only change appearance where a genuine direct comparison supports it |
| Material / Modern / 2026 | CRONCH originals rather than historical OS modes | Preserve existing modern tools, gradient, clipboard, icon design and typing features |

A styling engine can represent these mode choices as data such as row proportions, face gaps, fonts, arrow shape, accent policy, popup geometry and icon IDs. Avoid having each style implement its own touch routing. Otherwise one mode can scroll an emoji grid correctly and another can misinterpret the same touch because the scroll boundary is defined differently. The shared viewport model must produce both drawing bounds and hit rectangles for the current style.

### 10.4 Candidate-strip presentation

A suggestion strip should retain the spatial relationship between the current text and the typing grid. When the result changes asynchronously, users need to know which candidate is the literal and which is a proposed alternative. A practical original design is a horizontally scrolling line with stable candidate IDs. The primary literal and most relevant alternatives are placed in visible cells, and an exact emoji match can be reserved a visible cell rather than appended after a long list. The number of visible cells is constrained by readable text and touch size, not by a fixed list length on every display.

The resource inspection suggests independent responsibilities for styles, items, bar and candidate model. The Kotlin implementation can mirror the separation conceptually with its own view objects and state, without using any original resource markup. The presentation model receives display text, insertion content, kind, stable identifier, selection action, score information if debug builds need it, and optional explanation metadata. It must never treat a display string as authority to perform an edit.

Candidate kinds can include literal, completion, correction, swipe alternative, contextual next word, emoji, add word, and clipboard action. An exact emoji match and a textual completion are not interchangeable, because one may replace a current word with a pictogram and another may append punctuation. The touch handler dispatches by kind and stable action, not just the candidate's visible text. This prevents accidental insertions when the layout updates as a finger is poised over a candidate.

A long suggestion should scroll horizontally without shrinking all labels to illegibility. An exact match should not disappear off-screen when a lower-priority list refreshes. The user's manual selection remains authoritative. The accent underline, when present, and cursor controller should share the chosen accent's actual color. Gradient styles should render the two endpoints on visible surfaces instead of using a single averaged color that looks solid.

## 11. Independent touch and gesture recognition

### 11.1 Taps and ambiguous boundaries

Microsoft's public description of contextual, invisible touch targets is an architectural insight, not a specification of the original scoring coefficients. An independently built Android engine can represent a tap as a normalized two-dimensional observation of a potentially intended key. Candidate key scores can be based on distance to the visible key center, calibrated touch dispersion, and a bounded character prior derived from the current prefix and context.

One possible original score is:

```
keyScore(k) =
    - spatialDistance(touch, keyCenter(k))
    + clamp(contextWeight * logCharPrior(k | prefix, context), low, high)
    + optionalLocalOffsetCorrection(k)
```

The first term prevents language-model preference from dominating a clearly intentional tap. The context term improves selection near boundaries. The optional local correction can learn a user's typical location within particular positions. The limits are important: a touch decisively in the middle of one key should generally stay that key, even if another character is more probable under a language model. Protected editor fields should use literal behavior or substantially reduced linguistic context.

The independent implementation should begin with a deterministic baseline: rank geometric neighbors, preserve exact-center taps, and generate spelling candidates using a fixed radius. Make adaptation opt-in and bounded. Apply it only when language and editor state permit. Measure the effect on replayed taps, including deliberately uncommon names or code fragments. An adaptive model that always changes rare terms into common ones may score well on a general prose corpus but fail a technical or creative user.

Touch calibration must be scoped to the layout and orientation where it was learned. A user may tap slightly left of the center on a wide layout and differently on a one-handed narrow layout. A normalized offset can be tracked per layout family or scale bracket without storing raw touch histories. Keep aggregate statistics, not passages of user's text. A reset must actually remove personalization rather than merely hiding the stored values.

### 11.2 Gesture recognition pipeline

Swipe typing handles a richer input signal than a sequence of individual tapped letters. The independent implementation can record ordered touch positions, with enough timing information to distinguish pauses, inflections, and pointer cancellation. A stable path sampler normalizes all points against the active key geometry. A gesture should enter decoding only once it meets a genuine movement threshold. A tap with slight drift should stay a tap. Touching space, backspace or a cursor controller must not accidentally start a word gesture.

The path can be resampled at approximately even arc-length intervals to reduce dependency on device touch sampling rate. Preserve the original start and end evidence; a short swipe loses much of its distinguishing information if its endpoints are discarded. Derive candidate paths from the known key centers for an independently licensed lexicon. A decoder can use a shortlist of plausible start/end letters plus length/shape information to avoid comparing every dictionary entry on every event. This is an efficiency choice, not an assertion about Microsoft's implementation.

Compare candidate shape and observed shape using a similarity function capable of handling variations in scale, speed, and small key-center deviations. A dynamic time-warping or elastic point-sequence distance is one independent option. Use a penalty for missing likely letter anchors and incorrect dominant direction. Remember that repeated-letter words may yield paths nearly identical to single-letter versions. The lexical candidate generator should represent those possibilities and let context/word frequency resolve ambiguity rather than inserting repeated points automatically.

A candidate scoring model can be explicitly decomposed:

```
swipeScore(word) =
     - shapeDistance(observedPath, expectedPath(word))
     - endpointMismatchPenalty
     - unlikelyLengthPenalty
     + boundedLogFrequency
     + boundedContextBoost
     + optionalPersonalTermBoost
```

These are original design terms. Their units and weights must be tuned against the project's own fixtures. Avoid blindly multiplying unrelated probabilities or combining uncalibrated scores; either normalize score components or use a bounded ranker whose dominance is tested. A long uncommon word with a strong geometric fit should be able to defeat a common but geometrically incompatible word.

The engine can display a trace updated on motion events without recalculating every candidate on the UI thread. During the gesture, provide responsive paint feedback from the captured path. The final decode runs in a bounded worker and posts the results for the current gesture/editor generation only. A renderer may choose modern smooth gradients or a classic solid trace; the decoder should produce the same result for the same normalized input.

### 11.3 Composing and committing

Swipe input includes an editing transaction, not merely an inferred word. If the current editor supports composition, keep the provisional text within an explicitly tracked composing range. On release, the winning path result becomes the committed word or a composing candidate, depending on editor support. The alternatives remain available until the relevant editor state changes. A contextual suggestion can be displayed for the next word without discarding the current alternatives prematurely.

Automatic space ownership needs a precise invariant. If the engine inserted one trailing space as part of the swipe commit, then a direct subsequent space action may acknowledge that space rather than add a second. In contrast, an intentional extra space typed later, after unrelated editing or a mode switch, should insert normally. Keep a single-use flag tied to the specific editor session and commit revision. Cursor movement, backspace, punctuation, explicit text editing, or a new composing transaction invalidates the flag. This avoids both double spaces and the opposite failure where the user cannot insert an intended space.

Candidate replacement must preserve punctuation and selection. Never replace an earlier portion of the document using a stale cursor. On a field change, clear composing state and all pending recognition callbacks. The output of a previous field must not appear in a newly focused field. In password, URL, search, code, or numerical editors, apply field-specific policies for spaces and suggestions. Those distinctions improve the feel of all styles without introducing a vintage-specific bug.

### 11.4 Performance and measurements

A gesture engine is not better simply because one synthetic test improved. Evaluate at least top-one and top-three ranking on fixed paths, gesture-to-commit latency, accidental gesture starts, error recovery and visible frame responsiveness. A test corpus should include short common words, repeated letters, similar paths, unusual names, punctuation transitions, typo-like path deviations, one-handed transforms, and language changes. Hold normalized path input fixed when comparing rankings across style changes; otherwise geometry differences can contaminate conclusions about the language engine.

A trimmed shortlist should preserve recall. Benchmark the shortlist against a more expensive evaluation in offline development, then choose a candidate budget that keeps nearly all relevant candidates while meeting latency targets. The final ranking stage can be more sophisticated because it is applied to far fewer words. This is a common way to make a local keyboard responsive without a server or a massive model.

The user should not have to wait for a background dictionary job while typing. Load immutable lexical data and compact indexes asynchronously before they are needed when possible. Keep a fallback literal/tap path working even while language data is loading. A missing or invalid dictionary should never cause the keyboard to disappear or freeze. Theme rendering should reuse brush, shader and path allocations when practical. Record performance metrics without recording personal typed text.

## 12. Contextual prediction, language support and privacy

### 12.1 A hierarchy rather than a magic dictionary

The historical Word Flow article establishes that contextual statistics and personal language mattered, not merely a word list. A modern offline independent engine can improve that design with compact language-specific indexes, phrase-based context, explicit word-completion and next-word models, and local customization. The goal is practical relevance, not a claim to have recovered the Microsoft model.

A base lexicon maps normalized forms to frequency weights, display forms, locale and flags. A prefix index returns candidate completions efficiently. A compact context index maps one or more recent tokens to plausible next words. An optional local lexicon represents explicitly added terms and bounded learned frequencies. The ranking engine combines these sources deterministically enough to test. Avoid embedding mixed-language terms in the same ranking list without a language-aware normalization and explicit multilingual policy.

A workable context strategy is a backoff model. When three or four preceding words have a reliable observed association with a candidate, use that evidence. If the phrase is absent or low-confidence, back off to shorter context. If context is unavailable, use the lexical prior. A next-word candidate after a completed phrase has a different task from completing a partially typed word. The prefix filter should constrain completions, while an empty prefix can enable phrase-conditioned predictions. A context lookup should never force a word into the editor.

Keep app/session context ephemeral. A user may type unrelated thoughts in two different applications. Crossing a field boundary, sentence-ending punctuation, or newline should reset or reduce context unless the user has explicitly opted into a well-defined local learning feature. Password editors should supply no personalized context or learning. Incognito and the Android no-personalized-learning capability should be honored by all ranking paths, including gesture alternatives, clipboard suggestions and learned dictionary access.

### 12.2 An offline engine can be advanced

An independently trained small language model is one possible future direction, but it needs careful cost evaluation. The model would need licensed training data, a reproducible training pipeline, quantization or compression, and a clear offline inference path. Merely branding a heuristic as artificial intelligence does not prove quality. Conversely, compact n-gram and phrase models already capture much of the useful short-context behavior that a keyboard needs. The right baseline should be simple enough to test and optimized enough to run in Legacy.

A larger contextual model could be optional in Modern. Its role should be limited to ranking or proposing a small candidate set, never silently modifying typed text. Load it lazily and provide a deterministic fallback. Avoid adding network permission for model download; bundle the intended model as appropriate for the edition, or use an explicit user-provided local import with verifiable provenance if the design calls for it. Models used to transcribe spoken audio are separate from models used to rank text. Offline Whisper transcription does not itself make a swipe or next-word ranker neural.

Measure improvements using sentences withheld from any development tuning. Include different registers, slang that the user cares about, formal writing, technical words, names, punctuation and multilingual transitions. Compare exact-word completion, next-word top-k, correction preservation and latency. A model that favors conversational English but destroys another language is not a general improvement. Avoid copying any old handset dictionary, language probabilities, or training corpora; use public-domain, permissively licensed or project-authored data, with attribution and license records.

### 12.3 Language layout and editor semantics

The control panel resource evidence from WP8.1 and 1709 is an important reminder that language configuration is not just a row of country labels. A language can require a different keyboard geometry, script, case rules, word boundary logic, IME composition procedure, emoji associations, punctuation conventions, and normalization. For Latin-script languages, accent and diacritic behavior is especially important. Lowercasing for lookup and lowercasing for display need not be identical. Turkish dotted/dotless I, for example, demands a locale-aware policy. Search normalization should avoid erasing the user’s intended accent or script.

Unicode handling must distinguish code units, code points, grapheme clusters and editor selection offsets. Android APIs commonly use UTF-16 indices, while a user considers an emoji family sequence, a letter with combining marks, or a skin-tone variant to be one displayed character. Deletion and navigation test suites must include such examples. A gesture decoder based on English QWERTY key centers should not claim full support for scripts that require a syllabic or phonetic conversion engine. The existing supported language set and actual dictionary packs define what the app can guarantee.

When the user switches language, update the key geometry, base and contextual model, suggestion strip and emoji mapping in one coherent transaction. In a multilingual profile, keep the active language visible and make cycling/long-press selection predictable. The original manuals document conditional language key visibility; an independent app can keep that behavior for the classic profile while maintaining an optional modern toolbar shortcut elsewhere. Ensure that asynchronous dictionary loads from the old locale are discarded after a switch.

### 12.4 Emoji suggestions as typed semantic candidates

The historic WP8.1 product documentation describes contextual emoticon recommendations. The independent app already benefits from modern Unicode annotations and a broad emoji panel. The key improvement is how those mappings reach the candidate strip. A typed term with an exact emoji keyword match should not be relegated after every textual alternative. Reserve a visible position for a strong match when typing a normal-language field, without displacing the literal or hiding the top text completion. Example: when a user writes a food term with a direct mapping to a pictogram, display it as an optional choice. Selecting it should follow a clearly specified replace or append policy.

Separate base emoji mappings from aliases. Unicode names and standard annotation keywords are useful; the project can add its own playful aliases and categories. Keep offensive suggestions under the user's explicit filtering policy and avoid unexpected abusive auto-insertion. Skin-tone or gender variants should not flood the strip if they are semantically identical for the current word. Display a representative choice and allow a long-press or panel action to select variants. Every emoji in the panel can have a searchable annotation without being automatically recommended for every related ambiguous term.

The emoji panel needs a layout and gesture model at least as coherent as the keyboard. Category bar positions may differ between styles. Generate their draw and touch rectangles from one snapshot. Scroll gestures must route to the visible grid in all modes, not a region calculated for another style. Long-press variants and favorites should not cause the scroll listener to consume a short selection. The language selector and the usual return-to-letters control should remain predictable.

## 13. Cursor controller, editing, clipboard and screenshot paste

### 13.1 Why a nub can skip lines

A controller can appear visually correct yet fail editing if the motion rate and editor movement commands are mixed together. The user's reported symptom, movement from line one directly to line three, is a behavioral bug that must be tested independently of the arrows. Potential causes include multiple steps emitted for one touch delta, both drag and repeat code firing for the same event, conversion of pixel motion into too many text steps, or disagreement between logical newline positions and visually wrapped rows. The specific bug in a build requires evidence from its source and runtime; this section is a design specification rather than an assertion that one cause has been proven in Microsoft's keyboard or our current build.

Use one active cursor-navigation state machine. A touch begins when the finger captures the visible nub region. Record a stable geometry and editor token. During movement, accumulate normalized residuals separately for horizontal and vertical directions; choose a dominant axis or intentionally defined diagonal policy. On crossing one movement threshold, emit exactly one semantic step and subtract the amount spent from the residual. Do not translate a large single-coalesced motion event into a burst of unbounded line movements. If multiple steps are wanted, queue or rate-limit them and wait for the next animation/timer tick as appropriate.

Edge-repeat behavior needs explicit ownership. Ordinary movement and held-at-edge repetition are two distinct states. A transition into repeat must clear any leftover movement accumulator that would duplicate the first repeated step. If the user reverses direction or releases, cancel the repeat task immediately. Update directional highlight from the same accepted action or direct input direction, with deterministic behavior for all four directions. Draw no active arrows after capture ends. The renderer should read the directional state, not determine it.

The host editor may support key events or semantic navigation differently. For vertical movement, the preferred adapter should request a single line-up/line-down action through the ordinary Android editor interface whenever supported. Do not approximate a displayed row using a guessed number of characters, because visual wraps vary with font, width and script. Preserve a preferred horizontal column if the host exposes the appropriate movement semantics. Where the editor does not provide reliable line navigation, use a documented fallback or disable the misleading behavior rather than claim exact visual-line control.

Testing must distinguish a sequence of newline-separated lines from visual wraps of one logical paragraph. Use an editor with three short explicit lines, then one with soft-wrapped text. Start at the middle line, move up once, and assert the position enters the preceding displayed line. Repeat downward. At a boundary, assert the caret does not overshoot into an unrelated paragraph or collapse a user selection unexpectedly. Verify the same operation in normal, one-handed and split layouts, and with left/right motion as well. Observe the arrow highlight and caret movement together.

### 13.2 Screenshot paste is not identical to clipboard paste

The historic visual research does not establish that Windows Phone automatically placed a newly taken screenshot into its keyboard clipboard. In Lumia Keyboard Reborn this is a distinct contemporary capability. An Android screenshot might be indexed in MediaStore, saved to an OEM-specific location, shared manually, or subject to the current media permission model. Clipboard APIs report copied items; a saved screenshot is not necessarily copied. Therefore a reliable feature should handle screenshot discovery separately from regular clipboard ingestion.

The source should distinguish at least the following states: automatic screenshot discovery enabled, media permission denied, partial media access, allowed access, no recent screenshot, indexed screenshot pending, candidate available, and an explicit paste action. If the app cannot access the media item under Android's permission rules, it must not silently try to bypass those rules. The app may offer a system-mediated file or image picker, or an explicit “share to clipboard” workflow. A user who intentionally grants permission should have a clear explanation of what data it permits.

Media indexing can be asynchronous after the accessibility or screenshot UI disappears. A detector can listen for permitted change notifications and perform bounded retries with explicit expiration. Maintain stable IDs for already considered items, rather than using only a timestamp whose semantics may vary among OEMs. Use independent heuristics informed by actual allowed media metadata and user-visible behavior. Keep the detector local and bounded; it should not enumerate every photo unnecessarily. Do not treat any recent image without enough evidence as a screenshot. Treat derived image content and paths as private.

Image insertion into a text field is separate: the editor must advertise suitable rich-content support or accept a user-selected share workflow. A keyboard may offer an image candidate but fail at committing it when the recipient editor does not accept that content type. Conversely, a screenshot might not appear in the strip even if rich-content insertion works. Test discovery, presentation, and commit independently. A diagnostic should report stage-level status without logging the user's actual screenshot content, file path, or typed messages.

A realistic regression includes an Android emulator with test media records, an OEM phone (the user's Xiaomi), denied permission, full media permission, and selected-photo access when applicable. Take a screenshot while a field is active; take a screenshot in another app then reopen the keyboard; test delayed indexing; test with clipboard suggestions disabled but screenshot suggestions enabled; test duplicate notifications; test no screenshot found; test screenshot permission revoked. Then choose the image and ensure the host editor either accepts the permitted rich content or gives a clear supported alternative. Passing synthetic tests does not prove the OEM screenshot trigger is fixed; the user's physical-device report is decisive.

## 14. Implementation boundaries, testing, and release criteria

The proposed research-driven app changes should be separate from the current public source until private test acceptance. The existing independently developed modern functions are not research casualties. Preserve offline voice transcription, clipboard history, emoji coverage, toolbars, custom themes, CRONCH mode, cursor controller, gesture decoder and supported Android editions. Where a proposed historic presentation conflicts with modern convenience, put the historically styled appearance in the theme and retain the user's choice of functionality.

A disciplined regression suite can be organized by responsibilities rather than one enormous UI snapshot:

| Test family | Example fixture | Pass condition |
|---|---|---|
| Layout | WP8.1 portrait reference ratio | Four rows within measured tolerance, expected editor-specific bottom roles |
| Layout | One-handed / normal switch | All drawn keys, hit tests and cursor anchor use same transforms |
| Layout | Change classic to modern while finger active | Old gesture canceled, no stale selection |
| Themes | Apply accent/gradient | Active keyboard updates immediately; both gradient endpoints visible |
| Themes | Enable/disable CRONCH | Theme list updates without switching keyboards |
| Candidate | Literal uncommon word | Literal remains visible and is not overwritten by ranking alone |
| Candidate | Exact known emoji term | Optional emoji appears visibly near the front |
| Candidate | Long suggestion | Horizontally scrollable, readable and stable while touched |
| Gesture | Identical normalized path across two themes | Same candidate scores and text |
| Gesture | Swipe then press space | Exactly one trailing space when it belongs to that commit |
| Gesture | Rapid style switch then swipe | A new path starts against current layout, no stale disabled touch state |
| Context | Known phrase preceding a prefix | Relevant completion ranks above unrelated high-frequency result |
| Context | Same prefix in password/incognito | No personalized/context-sensitive prediction |
| Context | Move to new editor | Pending response from old editor discarded |
| Cursor | Three explicit lines | Single direction action advances/retreats one line, not two |
| Cursor | Soft-wrapped paragraph | Host-aware behavior, no assumed fixed chars per line |
| Cursor | All four directions | Arrow cues update and clear correctly on release |
| Clipboard | Empty / denied | No hidden access attempt; clear state |
| Screenshot | Delayed OEM indexing | Optional recent screenshot candidate appears once with allowed access |
| Screenshot | Host lacks rich-content support | Clear compatible fallback, no phantom paste success |
| Emoji | Grid scroll in each visual style | Hit area matches actual category/grid positions |
| Permissions | Both editions' APK manifest | No INTERNET or unrestricted network dependency |
| Voice | Modern offline model | Recognition without server access where supported |
| Build | Signature/version/manifest | APK verification, matching intended signer, reproducible version metadata |

Some requirements deserve explicit negative tests. A number-pad editor should never remain active after switching back to a normal text field without a device-specific reason. A theme update must not trigger swipe decoding with outdated key rectangles. A context task scheduled while typing one sentence must not accidentally complete another sentence after a cursor movement. A pasted screenshot result should not be proposed if access has been revoked. An exact emoji match does not justify learning sensitive clipboard content.

Private test sequencing should preserve causal clarity. First add or refine profile geometry and presentation, with explicit provenance and no engine changes. Run the existing swipe benchmark on the unchanged decoder. Then improve the context ranker behind its independent interface and repeat the benchmark along with prefix and phrase fixtures. Next address cursor and screenshot issues in independent changes, with direct test coverage and device verification. Retest style switching, gradients, CRONCH theme refresh and emoji scrolling rather than assuming those unrelated features remain correct.

Timing claims should be based on measured end-to-end behavior on the same hardware and input corpus. A fast modern processor is not proof that an algorithm is more accurate than Word Flow. Use repeated trials with a fixed reference text set and record latency distributions rather than one best time. If original Lumia hardware is available, capture version/settings metadata before comparison. On a current Android phone, compare normal/one-handed layouts with identical text and gesture roles. A build that improves the proposed metric while worsening another is not ready merely because it has a higher version number.

For release, require passing core regression tests, signed/verifiable APKs, source provenance, no external Microsoft payloads, no network permission, and physical confirmation of unresolved bugs. The private build should be offered as a tester only after research-informed changes are applied and the user authorizes distribution. Public claims should say exactly what was observed: “based on analysis of these five stock packages and the official later emulator; independently implemented” is a defensible statement. “Pixel-identical Microsoft keyboard, exact Word Flow internals” is not.

## 15. Sources and reproducibility

Manufacturer manuals are primary documentation of intended behavior, even when an original manufacturer-authored PDF is preserved by a carrier or an archive. They have been summarized rather than copied. Published product screenshots are used as measurement references, not as app images.

- Nokia Lumia 900, 2013 user guide, keyboard section, pages 22–25: [archived manual](https://manualzz.com/doc/2079270/nokia-lumia-900-smartphone-user-guide).
- Nokia Lumia 520, 2013 user guide, keyboard section, pages 32–34: [carrier-hosted PDF](https://one.nz/MEDIA_ProductCatalog/m11310805_Nokia-lumia520-userguide.pdf).
- Lumia with Windows Phone 8.1 Update user guide, keyboard section around pages 43–45: [manufacturer document preserved as PDF](https://files.customersaas.com/files/Nokia_Lumia_930_User_manual.pdf).
- Lumia with Windows Phone 8.1 Update 2 user guide, pages 43–45: [carrier-hosted PDF](https://www.spark.co.nz/content/dam/kb/public/images/ibase/mobile_devices/MicrosoftLumia640/Microsoft%20Lumia%20640%20-%20User%20Manual.pdf).
- Lumia with Windows 10 Mobile user guide, 2015, pages 47–51: [manufacturer document preserved as PDF](https://files.customersaas.com/files/Microsoft_Lumia_950_User_Manual.pdf).
- Microsoft engineering explanation of Word Flow in WP8, December 2012: [Windows Experience Blog](https://blogs.windows.com/windowsexperience/2012/12/06/the-secrets-of-the-windows-phone-8-keyboard/).
- Microsoft Research, April 2014: [Shape-writing research and product integration](https://www.microsoft.com/en-us/research/blog/microsoft-brings-worlds-fastest-texting-windows-phone-8-1/).
- Microsoft Devices Blog, May 2014: [Word Flow deep dive](https://blogs.windows.com/devices/2014/05/09/worlds-fastest-texting-word-flow/).
- Microsoft Windows Experience Blog, July 2014: [typing interaction guidance](https://blogs.windows.com/windowsexperience/2014/07/01/5-tips-for-tip-top-typing-on-windows-phone/).
- Microsoft Devices Blog, October 2014: [Word Flow interaction guidance](https://blogs.windows.com/devices/2014/10/01/swipe-send-best-word-flow-tips-lumia/).
- Microsoft Devices Blog, September 2015: [symbols, accents and add-word guidance](https://blogs.windows.com/devices/2015/09/07/swipe-and-send-part-2-more-keyboard-tips-for-windows-phone/).
- Microsoft, January 2015: [Windows 10 briefing, keyboard and one-hand interaction](https://news.microsoft.com/speeches/satya-nadella-terry-myerson-joe-belfiore-and-phil-spencer-windows-10-briefing/).
- Microsoft official [Windows SDK archive](https://learn.microsoft.com/en-gb/windows/apps/windows-sdk/downloads-archive), identifying Windows 10 Mobile emulator 15254.1.
- Microsoft official [Windows 10 Mobile end-of-support notice](https://learn.microsoft.com/en-us/lifecycle/announcements/windows-10-mobile-end-of-support), identifying 1709 as the last mobile release.

The accompanying quantitative evidence bundle contains machine-generated JSON records with package identities, source-range hashes, resource table observations, decoded logical file hashes, settings categories, and relevant static PE interface observations. It excludes original firmware data and proprietary assets. This evidence is retained for reproduction and audit. Any subsequent revision should preserve that distinction between independently written explanatory text and the original vendor content.

## 16. Conclusion

The actual package study shows evolution in text-input components and resource handling, but the most useful public explanation is that a keyboard becomes trustworthy when touch interpretation, language context and stable visual geometry cooperate. Windows Phone 7.8 supplies a classic tap-first reference. Windows Phone 8 introduced a more context-aware Word Flow identity. Windows Phone 8.1 documented shape-writing and contextual emoji. Update 2 supplies a verified later variation rather than an excuse to invent new visual differences. Windows 10 Mobile adds a cursor-editing control and follows its own resource structure. The official 1709 emulator gives an authentic later operating-system reference, while the stock Lumia 950 still anchors 1511.

Lumia Keyboard Reborn can preserve those useful interaction ideas and its own visual identity while continuing to improve. It need not recover unaudited vendor internals, distribute closed assets, or pretend a benchmark has been won before comparable tests exist. The best outcome is a coherent independent Android IME whose historic profiles are carefully informed by evidence, whose modern features remain robust, and whose offline privacy promises are verifiable.

**CRONCH Labs — powered by bass, compiled by poultry.**

## Appendix A. Exact machine-observed payload identities and evidence

The hashes below identify logical data streams actually read and decoded. They are reproducibility fingerprints, not a license or a claim of executable behavior. Resource names identify the data examined.

| Reference | Selected file | Logical bytes | SHA-256 |
|---|---|---:|---|
| WP7.8 | `dictionary.0409.dat` | 12,986,742 | `8996c9ec0449a777ea277ae13d35ee507642125b5ea3908d5e078eb29e30cf0b` |
| WP7.8 | `keyboardcplres.dll` | 17,880 | `6ec609afae56fb1db384db6534b9376a6b4e1364af8e20355dcb1d3f17779729` |
| WP7.8 | `keyboardcplres.dll.0409.mui` | 13,784 | `90a0356d77f4be784caddc8bfde73d191b3e8cbe5c5c418dc4b75d2bacc7e329` |
| WP7.8 | `keyboardcpl.xml` | 660 | `09d4ddeb1423548ac0ecb0d28837b558fe687bda4a9adaa526faebcc03df9247` |
| WP7.8 | `SuggestionsBar.dll` | 99,800 | `b5cf6171e57c80c66c8c45de62c640a1ed834b784f16ff470c2b56cbf0615ba3` |
| WP7.8 | `mxipupdate_TouchInput_1.provxml` | 354 | `57f379855c2913d51aa68a901349b5d8788c10695dc48be62c9b9a23daadf577` |
| Lumia 520 | `SuggestionsBarAssets480x800.dll` | 8,192 | `2ebe49e90f02aa222173e19bb3847f9301cde1aa1f74a00d557874007f9fc122` |
| Lumia 520 | `SuggestionsBar.dll` | 110,592 | `b4d8379eb373a8e313b5c778a84579f64850ea3aeac96773b994e9fa8b104642` |
| Lumia 520 | `EmoticonAssets.dll` | 2,134,016 | `7478dd3543185ead5586a3c099c9970a40849b1c6b80977ddeecb8b19c41c60c` |
| Lumia 520 | `KeyboardCPL2Assets480x800.dll` | 8,192 | `847c4b9ee6270bd5f62f22f80dcdfafa0969cad2576bbb2f10a4ab9cabdcdfe9` |
| Lumia 520 | `KeyboardCPL2Assets480x640.dll` | 12,288 | `d4d9fedfd1e5b37e267516e6865310d2fabc2dc7b4c34fe68902929ce3021313` |
| Lumia 520 | `KeyboardCPL2Assets720x1280.dll` | 12,288 | `1c901d2e81fa882433d5e32328295b5a97fcc20eb93069bd88e8eda297c49e3b` |
| Lumia 520 | `KeyboardCPL2Assets768x1280.dll` | 12,288 | `cc5c98c6d8437cb202ab9ed9cf7b743d132417b6ce2573f66b248a1f6a7fa5c7` |
| Lumia 520 | `KeyboardCPL2Res.dll` | 20,480 | `6e7fbf8d57738d4bba9039da81ad7471141b966bf512d2937665c0fc92af4814` |
| Lumia 520 | `KeyboardCPL2dll.dll` | 69,632 | `14d4fdcadf313de132467264fd330aa35f77b519340fca2d59701fdc2abab8b3` |
| Lumia 930 | `SuggestionsBarAssets1080x1920.dll` | 8,192 | `39d7a6e2678d550bc04bf07975be96d7705b8f206a8069e037388e8d2bdffc6a` |
| Lumia 930 | `KeyboardCPL2Res.dll.mui` | 8,704 | `9e117efd2638b63b6757390ef46645fd74efc70a70d04adda43053ee909d6847` |
| Lumia 930 | `KeyboardCPL2Res.dll` | 24,576 | `e469a852a5075a9eab39976a3b55e9020f8f4bbbbc66f2806c223a02e1de10fb` |
| Lumia 930 | `Windows.UI.Core.TextInput.dll` | 65,536 | `f3b5eb75c93708af791009458ab9781102a541808df174cc1e997724cce8c2c0` |
| Lumia 930 | `TextInputFramework.dll` | 118,784 | `ec600be8af23d276551a4e6a3f38321af5cee0b8569b885401263100baca9cfc` |
| Lumia 930 | `SuggestionsBarRT.dll` | 126,976 | `c62dc33724141c579d47682b094774247897dee3773ed3a223008a9e30e92e4a` |
| Lumia 930 | `SuggestionsBar.dll` | 151,552 | `bc03b216593ad76e951d33865fb381208fc20c43966e7b29dbb34df25a8f347e` |
| Lumia 930 | `EmojiDS.dll` | 36,864 | `fa79b03ab1ca3c25972e6553012ae19946e4933a92ae92dad0441041d975e82e` |
| Lumia 930 | `KeyboardCPL2Assets1080x1920.dll` | 8,192 | `dcf1d357d3979171c29f318efd14ad8f17300a80e996b5630fa8b1d2adf3edd3` |
| Lumia 930 | `KeyboardCPL2dll.dll` | 77,824 | `47c5585f03388e12d3d5e2b59a1afee79a211c4ab27cc3de73b20e83f6b5e79a` |
| Lumia 640 | `SuggestionsBarAssets720x1280.dll` | 8,192 | `bc1fded1546c30497f01a6acdc4fbc6e3747c295bd8f125c7e0b44a221b3a49c` |
| Lumia 640 | `KeyboardCPL2Res.dll.mui` | 9,728 | `dff35aed2062e1a09ead9929a0dd3dd274da1b99b58ffdaf0061231b37fb6623` |
| Lumia 640 | `KeyboardCPL2Res.dll` | 24,576 | `e0efc85511e776b130fce8443d5664b84ea0a49f6319456da490c9ccb7c6b888` |
| Lumia 640 | `Windows.UI.Core.TextInput.dll` | 61,440 | `1801067a6d72731248ad62911b7b93a365e02de76e1729e9f728c90274793300` |
| Lumia 640 | `TextInputFramework.dll` | 114,688 | `17ba4f96ab3ed4c255c02f1cbf22de208003cc831b6e8d3d1fcda669de2b4912` |
| Lumia 640 | `SuggestionsBarRT.dll` | 122,880 | `d6d4ac60bb8e650d318f305a2461bad2449e8c71ba8054f8c8f3fb80d95c3984` |
| Lumia 640 | `SuggestionsBar.dll` | 151,552 | `fd577e8e5396d2640fe4c31f27ba9ada587eeda50f7f6908b1184ab066be280c` |
| Lumia 640 | `EmojiDS.dll` | 32,768 | `5f345c5ee0dce1f2e907b68c3db6ac227f0b4a31037d8cf2f7959e8f7c1813f6` |
| Lumia 640 | `KeyboardCPL2Assets720x1280.dll` | 8,192 | `68e9328819caefce325a0f2fdfd1ee99d0210134b6416959dc288e49e9e9c0af` |
| Lumia 640 | `KeyboardCPL2dll.dll` | 98,304 | `d5f9c962d7831ec4ebf0d72a1db00cf20282a0397bf4fab49f5b6ebc20f3931e` |
| Lumia 950 | `SuggestionsBarAssets1440x2560.dll` | 12,288 | `ea321415c940c7995449764e730234960483cb91707a7ac839adc5415cfd8ce2` |
| Lumia 950 | `KeyboardCPL2Res.dll` | 36,864 | `c364e980c72705bed4c0aa04d43fa05ab4e2795fa440723fcf2801f69ae73874` |
| Lumia 950 | `SuggestionsBarRT.dll` | 126,976 | `dfea3ff5069f42ac14abc0a06d20b24eb98c3580c83833b7e68508a381555ad1` |
| Lumia 950 | `Windows.UI.Core.TextInput.dll` | 135,168 | `62275a4d3df9be1801503d58c617e606f524c496620025d3e27da0904223cdbb` |
| Lumia 950 | `SuggestionsBar.dll` | 139,264 | `23dbb0c83ae94ef84686fdf01eb998facd7b28ae26dfcc1387b5aa02d411d0c6` |
| Lumia 950 | `TextInputFramework.dll` | 245,760 | `eb49d75040cf6d064e27e4c666e773ef8959ebddb948e7ee7435d62cde6fa7a2` |
| Lumia 950 | `EmojiDS.dll` | 36,864 | `25ab9e7a4d2f548b467d11e7ab44ede7a975c9cd6f9fa645bf230cae28f5dbfb` |
| Lumia 950 | `KeyboardCPL2Assets1440x2560.dll` | 12,288 | `0b1b1736911d210c484b6590ef54855b5c1462e61861e19d7e0507aa41ad3527` |
| Lumia 950 | `KeyboardCPL2dll.dll` | 110,592 | `1c5281eed0949e484aadf584b43671513ce9e156f0e570211e4b2e852c97b418` |
| Lumia 950 | `KeyboardCPL2Res.pri` | 763,856 | `8a18a60f53a96bc3e06cc786072b89f4489878292226eb66726ad21217a41851` |
| Lumia 520 additional | `KeyboardCPL2Res.dll.mui` | 7,168 | `ccd55eb6d312953eabaf9114392d103372a41924c9e78054a8acfabf0bda4ee6` |
| Lumia 520 additional | `KeyboardCPL2Assets480x800.dll` | 8,192 | `847c4b9ee6270bd5f62f22f80dcdfafa0969cad2576bbb2f10a4ab9cabdcdfe9` |
| Lumia 520 additional | `dictionary.0409.dat` | 20,447,778 | `246e6f5686468f5e8085ccff465a2f89d3a39e69ac13446a7fed00706c0cdfae` |
| SDK 1709 x86 | `SuggestionsBarAssets1080x1920.dll` | 12,288 | `754226a6aa58b2dec84b39c3da0ad9d0d2f84cb22206ae3c6dc52e07bf837845` |
| SDK 1709 x86 | `SuggestionsBarAssets1440x2560.dll` | 12,288 | `0ac030a35094b9969b8b5f22d4e5ffe26a794cc95f80f4ee21bb3f514772cd98` |
| SDK 1709 x86 | `SuggestionsBarAssets480x800.dll` | 12,288 | `b003fa7516c747a2ac438963f32e023e8385c20e57ab09cebb746ef32bb284b5` |
| SDK 1709 x86 | `SuggestionsBarAssets540x960.dll` | 12,288 | `5a30b8f4ed4537cb057a1ac0f9c97b84ebbb1584b917ede3529418a351d471e9` |
| SDK 1709 x86 | `SuggestionsBarAssets720x1280.dll` | 12,288 | `a2521e9ea7ea6a6c2fdd82661dc7381b7733e4df68b0bd4342cee717a89faf3c` |
| SDK 1709 x86 | `SuggestionsBarAssets768x1280.dll` | 12,288 | `927945ad3abedb1963ade33ff9eccc117168c4123766f2e4fa5336f54c7566f7` |
| SDK 1709 x86 | `KeyboardCPL2Assets1080x1920.dll` | 12,288 | `029c19c7f504d908e6d4e8e75457a547e4655325a374a091791dfd6de760641c` |
| SDK 1709 x86 | `KeyboardCPL2Assets1440x2560.dll` | 12,288 | `8206ca2ed12795cd784e76e9ae878f6c276c3c16bb613dd6037a8c3cd34b1265` |
| SDK 1709 x86 | `KeyboardCPL2Assets480x800.dll` | 12,288 | `008ff7557a512b550c502dcc7f045e5008bdfd493fb768e069e9ab043bf73d36` |
| SDK 1709 x86 | `KeyboardCPL2Assets540x960.dll` | 12,288 | `a4ba0d22ac9b17f0f2ef3cc3168a9ffbc84c8eef353d37f93a1820477121e6ee` |
| SDK 1709 x86 | `KeyboardCPL2Assets720x1280.dll` | 12,288 | `ffbb938387e7701e749eb8abb77a7a82ed6a060e248ee13bcf897568b5c3bead` |
| SDK 1709 x86 | `KeyboardCPL2Assets768x1280.dll` | 12,288 | `8f4524835046d1520f1de724fd5cd5f738fc8f4f78bc9d2ef4c82e90ed6f68d8` |
| SDK 1709 x86 | `KeyboardCPL2Res.dll` | 36,864 | `9ef7e19cd98cf33cb39dfb339468b9266be2af1914a13598bb74a6e13c359428` |
| SDK 1709 x86 | `KeyboardCPL2.exe` | 122,880 | `8d890c7cbf528e468ca268032c65ef72302f00351e08b861fba5e034764db389` |
| SDK 1709 x86 | `KeyboardCPL2dll.dll` | 147,456 | `bb92e65ace2ee2e1369d4d9b555c7cc9bb19d10799288752e90c49508571ca81` |
| SDK 1709 x86 | `KeyboardCPL2Res.pri` | 732,352 | `fed103e16bd6a4c94d3b7ad2c3fe9009b1f759e9f5c0ced61efbabb55391fc47` |
| SDK 1709 x86 | `EmojiDS.dll` | 43,008 | `d5eadde9aa6255caf74de4b204c36e62216bf882596838fdfeb4e4a3d940f4d5` |
| SDK 1709 x86 | `SuggestionsBar.dll` | 86,016 | `7db0754f302b756c35d515b0b39c99591457abd34811675c0ef5aa8334c7574a` |
| SDK 1709 x86 | `SuggestionsBarRT.dll` | 90,112 | `d51174ad10813a5ab81cd85a2c91e5b2df6e26b6519fea7d9fb9e2baceaf8197` |
| SDK 1709 x86 | `KeyboardSettingsHandlers.dll` | 245,760 | `1faa48a999083b94ceee69cce9bc78d5a63f48237118e608ce5d20f4fb1920c3` |
| SDK 1709 x86 | `Windows.UI.Core.TextInput.dll` | 369,152 | `5165f91a363ed2e7dcb85bab77370eb3bf787436f017ff2dd8cbf3080da331ce` |
| SDK 1709 x86 | `TextInputFramework.dll` | 413,400 | `71a71a14940bebf63a75a726cdc49a8924d3bcd3302e0255cf2f9a9a7e9f6bbf` |

## Appendix B. Suggestion-bar inner resource comparison

| Resource | 520 bytes | 930 bytes | 640 bytes | 950 bytes | 1709 x86 bytes | 930 vs 640 inner hash | 950 vs 1709 inner hash |
|---|---:|---:|---:|---:|---:|---|---|
| STYLES.UIX | 1657 | 1578 | 1578 | 1578 | 1578 | identical | different |
| SUGGESTIONITEMS.UIX | 3063 | 4078 | 4078 | 4110 | 4030 | different | different |
| SUGGESTIONSBAR.UIX | 13656 | 9312 | 9312 | 9340 | 9316 | identical | different |
| SUGGESTIONSCANDIDATEMODEL.UIX | 1360 | 1850 | 1850 | 1935 | 1935 | identical | different |
| _DATATABLE.UIB | 9773 | 15113 | 15113 | 15114 | 15080 | different | different |

## Appendix C. Static import/export observations

The selected 930, 640 and 950 Windows.UI.Core.TextInput files import TextInputFramework, which gives a direct dependency edge from core input integration to the framework component. CoreMessaging is also directly imported in all three specimens. The 930 and 640 TextInputFramework files have six recorded exports each, the 950 nine, and the 1709 emulator fifteen. The corresponding PE file sizes and CPU architecture differ; these counts are observations of interface boundaries, not an estimate of code complexity or the complete set of available APIs. The 520 SuggestionsBar and keyboard control-panel DLL each have two named exports; the 520 control-panel DLL imports CoreUI.dll. The later 930 and 640 control-panel DLLs directly import CoreMessaging.dll and CoreUIComponents.dll. The initial 930 selective interface pass had a transient HTTP 503 when enumerating System32. A repeat pass later succeeded without directory or payload errors: 12 keyboard-related PE files were individually parsed, including the seven System32 files omitted from the first pass. The 930 core text-input module (ARM PE 0x1c4) exposes four exports (three named, one ordinal-only) and imports TextInputFramework, CoreMessaging and CoreUIComponents; the 930 framework exposes six named exports, consistent with the examined 640 framework’s six recorded exports. All repeated component hashes match the earlier independently read payloads. This closes the specific prior interface gap, not an assertion about runtime execution.

A dependency can reflect generic OS services (string handling, synchronization, UI, tracing) rather than exclusively keyboard behavior. Neither imports nor exports disclose the exact ranking or gesture model. The independent architecture guidance in this paper follows observed user behavior and public technical publications, not arbitrary guessing from module size.

## Appendix D. Acquisition and verification status

- Lumia 900: complete ZIP checked twice; image digests identical and CRC passed.
- Lumia 520: complete FFU; 25/25 prior source ranges matched.
- Lumia 930: complete FFU from previous research pass; 16/16 prior source ranges matched. Further sampled keyboard bytes, settings MUI, actual bar resource hashes were read again.
- Lumia 640: complete FFU; 24/24 prior source ranges matched.
- Lumia 950: entire RM-1104 059X4S8 FFU downloaded; 22,859 embedded SHA-256 chunks and all 31 distinct retained source ranges matched. Full archive SHA-256 recorded in Appendix I.
- Lumia 1020: entire RM-875 059T665 FFU downloaded; 11,199 embedded SHA-256 chunks and all 32 retained source ranges matched. Full archive SHA-256 recorded in Appendix I.
- 1709 emulator: all 28 external nonempty cabinet hashes verified against the official installer; selected MainOS logical keyboard files decoded; no dynamic test performed.


## Appendix E. Independent evidence audit (private working checkpoint)

An automated cross-reference of the retained evidence identified 77 distinct era/path/hash pairs (WP7.8: 6; WP8.0: 13; WP8.1: 12; WP8.1 U2: 12; W10M 1511: 12; W10M 1709 x86: 22). No conflicting hashes or byte counts appeared for any repeated logical path within the same specimen, and every SHA-256 quoted in the inherited draft was located in retained JSON evidence. Counts represent complete logical file payloads read and hashed, not mere directory names and not a claim that all locales or every OS file were inspected. The expanded WP7.8 scan was repeated from the independently reverified original ZIP and exact boot.img after an interrupted workspace. All 42 selected logical file records were decoded and hashed with no errors, including all 25 dictionary files (seven of just 28 bytes), keyboard settings executable/library/resources, localized settings files, KeyboardApi.dll, SuggestionsBar.dll, OnlineSuggestionsDS.dll, provisioning XML and the two feedback WAV files. For the WAV files, only format, byte count, hash and frame metadata were retained; neither sound is included in the app. Their 44.1 kHz, 16-bit mono streams respectively contain 3,330 and 1,063 frames, which are about 75.5 and 24.1 milliseconds. The four separate 208-byte IMGFS module-directory records were inventoried, not reconstructed as binaries. These observations support independent short selection and add-word feedback options and locale-separated dictionary behavior, without asserting the proprietary sound waveforms or algorithms. Lumia 640 US-English dictionary verification also completed, at 3,733,100 logical bytes. These hashes are recorded in the accompanying evidence. The selected 950 logical payloads are verified; the completed full-image SHA-256 and range cross-check are now recorded in Appendix I.


## Appendix F. Added WP8.0 higher-resolution cross-check

The Lumia 520 remains the 480×800 WP8.0 reference. The additional 768×1280 Lumia 1020 (RM-875, WP8 GDR2 8.00.10328, firmware 3049.0000.1330.1000, catalogue selection 059T665) complements it. The 520 specimen already contains a separate 768×1280 KeyboardCPL2 settings-asset bucket, distinct from its 480×800 suggestion-bar asset; neither settings icon dimensions nor compressed payload bytes alone establish keyboard key geometry. The 1020 cross-check has now read the actual 768×1280 SuggestionBar asset and the complete set of selected keyboard control-panel binaries. The 768×1280 settings asset is byte-identical to the corresponding 768×1280 asset shipped in the 520 package. Its light/dark Add icons are 69×69 pixels, versus 43×43 pixels in the 520's 480×800 bucket. Both display dimensions scale by exactly 1.6 (480→768 and 800→1280); 43×1.6=68.8, which is consistent with the actual 69-pixel resource. This is a concrete, observed example of resolution-aware scaling, but it is a settings icon, not a direct measurement of letter-key geometry. The 1020 768×1280 suggestion asset is 8,192 bytes, SHA-256 5803379b9780a05da16d9f6e66dbe110b49d819320b575e351e06f192932469a; its CONSTANTS.UIX is 1,084 bytes versus 1,080 bytes in the 520's 480×800 asset, while both data-table resources are 1,268 bytes. The corresponding SuggestionBar.dll has the same total size (110,592 bytes) but differs in full SHA-256. The internal STYLES.UIX, SUGGESTIONITEMS.UIX and SUGGESTIONSCANDIDATEMODEL.UIX hashes are identical; SUGGESTIONSBAR.UIX and _DATATABLE.UIB differ in both hashes and sizes (13,744 vs 13,656 bytes and 9,820 vs 9,773 bytes). This supports shared candidate-model and style resources with distinct bar-specific resources. The GDR2 build and display bucket differ simultaneously, so attribution of every changed byte exclusively to screen resolution would be unsound. The four keyboard settings resolution assets, control panel executable/library, base settings resource DLL, English localized settings MUI and EmoticonAssets DLL all match their corresponding 520 logical-file SHA-256 hashes. This is much stronger than the filename-only claim that high-resolution 8.0 existed. Normalize key edges and row pitch against reference screen width; use multiple observed resource and visual references rather than scaling a single screenshot by arbitrary DPI. The selected 1020 pass completed with 12/12 logical file payloads validated, no directory or payload errors, and 65,273,856 bytes of checked selective remote ranges in addition to bytes available locally. Its full US English dictionary logical payload is 20,447,778 bytes and matches the 520 byte-for-byte (SHA-256 246e6f5686468f5e8085ccff465a2f89d3a39e69ac13446a7fed00706c0cdfae). The exact keyboard-file findings were established independently before the full-image transfers; the subsequent complete 1020 and 950 FFU verification in Appendix I confirms every retained source range against the original full files. This does not establish emulator execution or unobserved runtime behavior.


## Appendix G. Private tester acceptance gate

The current independent source checkpoint must remain private until the study is finished and the owner has tested it. Test Modern and Legacy on the exact delivered APKs: inspect permissions and confirm no INTERNET permission; confirm offline typing and available offline voice paths using dummy text; re-run the unchanged swipe benchmark without treating synthetic accuracy as stock Word Flow parity. Report actual device responsiveness separately from replay accuracy. Public tester reports identified key-click volume and slight perceived delay. Existing volume control and Soft/None options must be tested for discoverability and default volume, rather than blindly reimplemented. Compare cold/warm short tap and swipe sequences to separate audible delay from input latency. Retest setup legibility after theme/accent changes, wrapped-line cursor motion and screenshot clipboard integration after the planned independent review. Confirm APK signing, version identity, checksums and installability. No source or release push until Kyle has tested and explicitly approves it.


### F.1 Selected 1020 actual file identities

| Component path | Logical bytes | SHA-256 |
|---|---:|---|
| `\Windows\System32\SuggestionsBarAssets768x1280.dll` | 8,192 | `5803379b9780a05da16d9f6e66dbe110b49d819320b575e351e06f192932469a` |
| `\Programs\KEYBOARDCPL\KeyboardCPL2Assets768x1280.dll` | 12,288 | `cc5c98c6d8437cb202ab9ed9cf7b743d132417b6ce2573f66b248a1f6a7fa5c7` |
| `\Windows\System32\SuggestionsBar.dll` | 110,592 | `1253105385af63b6b8982301748b1f546e425cbd3184b8a3b310ccc35257f697` |
| `\Programs\KEYBOARDCPL\en-US\KeyboardCPL2Res.dll.mui` | 7,168 | `ccd55eb6d312953eabaf9114392d103372a41924c9e78054a8acfabf0bda4ee6` |
| `\Programs\KEYBOARDCPL\KeyboardCPL2Assets480x800.dll` | 8,192 | `847c4b9ee6270bd5f62f22f80dcdfafa0969cad2576bbb2f10a4ab9cabdcdfe9` |
| `\Programs\KEYBOARDCPL\KeyboardCPL2Assets480x640.dll` | 12,288 | `d4d9fedfd1e5b37e267516e6865310d2fabc2dc7b4c34fe68902929ce3021313` |
| `\Programs\KEYBOARDCPL\KeyboardCPL2Assets720x1280.dll` | 12,288 | `1c901d2e81fa882433d5e32328295b5a97fcc20eb93069bd88e8eda297c49e3b` |
| `\Programs\KEYBOARDCPL\KeyboardCPL2Res.dll` | 20,480 | `6e7fbf8d57738d4bba9039da81ad7471141b966bf512d2937665c0fc92af4814` |
| `\Programs\KEYBOARDCPL\KeyboardCPL2dll.dll` | 69,632 | `14d4fdcadf313de132467264fd330aa35f77b519340fca2d59701fdc2abab8b3` |
| `\Programs\KEYBOARDCPL\KeyboardCPL2.exe` | 77,824 | `631e1d689aef91d6c7e1bcb3eb8424ade11f99a9aa513a405fde721ab7e9c7bc` |
| `\Windows\System32\EmoticonAssets.dll` | 2,134,016 | `7478dd3543185ead5586a3c099c9970a40849b1c6b80977ddeecb8b19c41c60c` |
| `\Windows\System32\en-US\dictionary.0409.dat` | 20,447,778 | `246e6f5686468f5e8085ccff465a2f89d3a39e69ac13446a7fed00706c0cdfae` |

The high-resolution comparison is actionable for independent layouts and does not license or incorporate any vendor assets. Specifically, preserve the stable 8.0 four-row grid, derive normalized gaps and key widths from genuine device visuals, and use the resource bucket relationships to verify scaling. Do not derive an undocumented key dimension directly from an opaque resource byte count.


## Appendix H. Final retained-evidence consistency check

The intermediate evidence audit contained 126 distinct era/path/hash pairs (expanded to 176 in Appendix J), with no conflicting repeated logical-file hashes or byte counts in this audit. The repeated expanded WP7.8 pass now has complete retained evidence: 42 of 42 selected logical payloads validated, with zero reported failures. Four separate directory-only module records were not treated as fully decoded logical files. This is a bounded keyboard-focused static study, not a claim of inspecting unrelated operating system partitions, every localized model, or proprietary prediction algorithms.


### H.1 WP7.8 expanded logical-file audit

| Logical file | Bytes | SHA-256 |
|---|---:|---|
| `dictionary.0409.dat` | 12,986,742 | `8996c9ec0449a777ea277ae13d35ee507642125b5ea3908d5e078eb29e30cf0b` |
| `dictionary.0804.dat` | 7,602,024 | `5c9fbd565eee0ef932496842e69c888222f352cb60182908a46c9f697f8d2dfb` |
| `dictionary.040B.dat` | 6,370,905 | `9527cfd0a7c919d1eb579bb99a70fff5a3addc28b7a8dc3887b0f8f51a9eba39` |
| `dictionary.0415.dat` | 4,486,827 | `8b2c443026ec194fd71e2f283dea718897cdd3e41b4490f6cf7eb70a0e99fac1` |
| `dictionary.0414.dat` | 4,469,961 | `a2a6f25ed0008722dab5fa8c7ad41dcff5e65d6153d9d9dc99a22e8b10e0580b` |
| `dictionary.0419.dat` | 4,414,476 | `c435cb5ab01c548099de6b4bb5679fe673b8e82fec1145a39743650d86f8680a` |
| `dictionary.0407.dat` | 4,189,134 | `bbc947e32c745d1fb92cc7fa56c283418a7a5981489746c40f9cae23e56eaed7` |
| `dictionary.0406.dat` | 4,044,585 | `33184c61dd9366e76a9ca467d076eb66e19e5b3a15a3492fe7656b528874c9dc` |
| `dictionary.0413.dat` | 3,788,706 | `ea16d19fa74eb082e989c9c95bc861f195779070160eecd824f6045b440edece` |
| `dictionary.041D.dat` | 3,393,417 | `83bb3689858789b5a524781b1a09f812dfc0804e8caa2bda8007af92286195c9` |
| `dictionary.0816.dat` | 3,136,197 | `fbb071addfdd47f5d7828f9efba7121dc89fad1380880743bc0689364539a5ef` |
| `dictionary.0C0A.dat` | 3,091,809 | `238e6768fa6d3b93e740102150b3ed42b56c038a8c1faef58f95d8f613baa471` |
| `dictionary.0416.dat` | 3,038,187 | `49b8c04b29b93f1887f99fb90f4532a10a90a40769a5a276dec12aa751bd4dc3` |
| `dictionary.0408.dat` | 2,841,420 | `84dc1368e704bab09e9d682f357b91039ef59a6f062b5efdc54cabcba0406c8f` |
| `dictionary.0410.dat` | 2,717,562 | `b65217ed99ccffa76e9e80761b909281e921f5ce72226c40981046128f961760` |
| `dictionary.040C.dat` | 2,536,599 | `3d12e032fbcadd1908e3cf62522e2a80fff659a630fb664601fc1ab344de91c6` |
| `dictionary.0809.dat` | 1,804,926 | `e034abf31b157bb45be05cc65b01ba0da919cd9da0d4a3e16177cff0eaacc6a7` |
| `dictionary.0412.dat` | 498,128 | `7f14724f198fe82a62672a7de9a3023543711dc3a1b9e6677d6d2cd11b02633a` |
| `keyboardcpldll.dll` | 75,224 | `27923f76da7b73cb4d90df1ce42e5f76d23f37e45ed4598893cae408a34cd9b9` |
| `keyboardcpl.exe` | 58,840 | `147b9f0451ae242ece21849139faea1abc807137f695969bdf2a6f6ac4a6620a` |
| `KeyboardApi.dll` | 21,976 | `ccff88a5e843217c0e95fdff5a737bb62f544eef27f2ee7af68d408d951ed96b` |
| `keyboardcplres.dll` | 17,880 | `6ec609afae56fb1db384db6534b9376a6b4e1364af8e20355dcb1d3f17779729` |
| `keyboardcplres.dll.0409.mui` | 13,784 | `90a0356d77f4be784caddc8bfde73d191b3e8cbe5c5c418dc4b75d2bacc7e329` |
| `keyboardcplres.dll.040C.mui` | 13,784 | `d492e2d321353b9d017c9f06c0d78b5e0b5341cfc6cdb184d685f295714ab0d7` |
| `keyboardcplres.dll.0410.mui` | 13,784 | `32537287ceec3f4d49654af8265f47eb6e80d49903fe0fb9a138d61cb69b2547` |
| `keyboardcplres.dll.0407.mui` | 13,784 | `2edeae77973adaa20eaee3ad646d2f2871d2b095caeb0b6ea7a33647cac9ee17` |
| `keyboardcplres.dll.0C0A.mui` | 13,784 | `8d8a8bf343a80e5cd845e2a3db2a157eb165234d69d2704df21d4bfeebef1350` |
| `keyboardcplres.dll.0816.mui` | 13,784 | `62a5365901d811eb3e1a5338adc6028bc35f9af5cad45798110dd243cb08e918` |
| `keyboardcplres.dll.0419.mui` | 13,784 | `e6e71c7dcc0dfa59fdfc89277d3b12780daf8eafe47504d4aac55c302fd7f28f` |
| `ImeAddToDictionary.wav` | 6,704 | `5a3f7e8d101d56525d4eb78ab933e7c7d80c0e654dd74c93bdafd8292507d478` |
| `ImeSelectCandidate.wav` | 2,170 | `d29ae92d90ff6919745ba1db469daee25c450a445270c24e738243fb6efe0ccc` |
| `keyboardcpl.xml` | 660 | `09d4ddeb1423548ac0ecb0d28837b558fe687bda4a9adaa526faebcc03df9247` |
| `dictionary.0405.dat` | 28 | `bb01b2c930afce9a7b553d3c0cdf450b9217b6ec0ebf154c692432925b5060a3` |
| `dictionary.040E.dat` | 28 | `bb01b2c930afce9a7b553d3c0cdf450b9217b6ec0ebf154c692432925b5060a3` |
| `dictionary.041F.dat` | 28 | `bb01b2c930afce9a7b553d3c0cdf450b9217b6ec0ebf154c692432925b5060a3` |
| `dictionary.0421.dat` | 28 | `bb01b2c930afce9a7b553d3c0cdf450b9217b6ec0ebf154c692432925b5060a3` |
| `dictionary.0422.dat` | 28 | `bb01b2c930afce9a7b553d3c0cdf450b9217b6ec0ebf154c692432925b5060a3` |
| `dictionary.043E.dat` | 28 | `bb01b2c930afce9a7b553d3c0cdf450b9217b6ec0ebf154c692432925b5060a3` |
| `dictionary.0464.dat` | 28 | `bb01b2c930afce9a7b553d3c0cdf450b9217b6ec0ebf154c692432925b5060a3` |
| `SuggestionsBar.dll` | 99,800 | `b5cf6171e57c80c66c8c45de62c640a1ed834b784f16ff470c2b56cbf0615ba3` |
| `OnlineSuggestionsDS.dll` | 38,360 | `9110fbc08b69e4333974686d24fedfff263501f3760f6ba3d0c9ccb3ab385851` |
| `mxipupdate_TouchInput_1.provxml` | 354 | `57f379855c2913d51aa68a901349b5d8788c10695dc48be62c9b9a23daadf577` |

### H.2 Adaptive implementation directive

The private 1.1.21 source review confirms normalized horizontal grid units, shared key rectangles for drawing and hit tests, one-hand geometry, and measured 8.1-specific row sizing. The new independent adjustment extends bounded width-responsive row and default-strip height sizing to the other classic eras, preserving default 360dp behavior, manual adjustments, a compact landscape cap, and Modern styles. It retains 8.1-specific measured proportions separately. Tests cover equivalent dp widths for 480×800, 768×1280, 1080p, and 1440p, narrow/wide and landscape, user overrides, and one-hand actual width. These are source changes/fixtures until the later private QA build; no claim that new tests or final APK have run. Keep 1.1.20 source and public release untouched for rollback.


## Appendix I. Final Lumia 1020 and Lumia 950 full-image integrity

Both complete FFU images were acquired end to end from the exact selected catalogue specimens. The download source length and entity tag were checked before each ordinary resumed transfer. The final FFU byte counts, complete SHA-256 digests, embedded security hash tables (algorithm identifier 0x800c, 128 KiB chunks) and previously captured aligned source-range digests were then checked independently; no mismatch occurred. Embedded hash-table consistency is not an independent verification of the OEM catalog certificate or signature chain.

| Reference | Complete bytes | Whole-file SHA-256 | Embedded SHA-256 chunks | Previous distinct ranges matched |
|---|---:|---|---:|---:|
| Lumia 1020, RM-875, 059T665, WP8 8.00.10328 | 1,468,268,544 | `730ffaa6f9e16da1203b85f46472753abe6dadfb74df781c6ad3e5557a005c89` | 11,199/11,199 | 32/32 |
| Lumia 950, RM-1104, 059X4S8, 10.0.10586 | 2,996,961,280 | `4fcd177127d3e00167afe3ea487e6d31c14dc77d8c341f4b5c1f16994a86c041` | 22,859/22,859 | 31/31 |

Each distinct remote range retained across the 950 firmware, suggestion, control-panel, interface and raw-resource reports was cross-checked against the completed original. The 1020 resource and dictionary reads were cross-checked against its completed original. The accompanying evidence records the range bounds, expected hash and matching result. The earlier bounded static research findings therefore apply to these exact full-image bytes, rather than partial, mismatched or silently substituted SKUs.

The two complete files are preserved in a private model-specific archive of ordered immutable binary parts. Concatenating all parts for each model was independently verified to reproduce its full size and digest; manifest receipts record all offsets and constituent SHA-256 digests. These archive parts are research inputs, never flashable individually or included in the keyboard application. Subsequent archival retention also recovered the exact previously verified Lumia 900 ZIP and 520, 930, and 640 FFUs. Their full byte counts and SHA-256 digests match the earlier receipts; the 900 ZIP again passed its CRC check, and the three FFUs passed 10,075, 13,405, and 14,263 embedded SHA-256 chunk checks respectively, with 25, 27, and 25 previously retained distinct source ranges matching. Exact reconstructed full hashes were confirmed from the archived parts. All six handset originals, 9,779,776,019 bytes in total, now reside in the private reusable model-organized archive, independent of transient scratch storage. The official x86 1709 emulator remains a separate provenance reference; its installer/CAB/VHD integrity was checked previously, but durable retention of the full emulator originals has not yet been confirmed.

### Research-to-implementation boundary

The comparative study covers 176 distinct logical-file observations across the six selected Lumia handsets and the 1709 emulator, including supported layout and scaling references, public documented settings/gesture behavior, input component interfaces and selected dictionaries, symbols and feedback metadata. Complete original firmware integrity does not change the distinction between observed data, documented behavior, and independent implementation choices. In particular, proprietary text-ranking algorithms, all locale/panel variants, touch physics, exact latency, and historical devices' runtime behavior were not reconstructed or verified by executing the vendor binaries. The independent app must use original code and assets, the measured reference proportions where available, and explicit device-dependent layout adaptation. The prior 1.1.20 remains a rollback checkpoint. Private 1.1.21 APK work waits for the owner's screenshot issue review; public release waits for device test and explicit approval.


## Appendix J. Final local-file reinspection after whole-image verification

The complete Lumia 950 and 1020 FFUs were opened again from their verified local originals, with network reads explicitly disabled. The reader decoded the signed-image descriptor map, checked the primary GPT, opened the actual MainOS NTFS volume, enumerated the keyboard-named components and selected system/settings locations, followed keyboard-named directory trees, then hashed each complete logical payload and inspected PE structure without exporting binaries. The result extends rather than replaces the earlier focused passes.

- **Lumia 950:** 8 relevant inventory directories; 12 complete keyboard payloads (1,775,568 logical bytes), zero read/PE errors and no skipped candidates. All twelve individually matched the earlier evidence. This includes the text-input framework, core integration, emoji, suggestions, settings executable/library/resources and PRI, plus the keyboard-CPL DLMNotification executable. The 950 keyboard-control-panel directory does not independently show the same locale-MUI pattern as WP8.0; the resource index is present. This does not establish absent language support.
- **Lumia 1020:** 58 directories, 63 candidate logical files (23,338,354 logical bytes), no payload/PE errors or skipped candidates; two optional root directories were absent in this older OS. All 12 prior payload hashes matched. One broad-name false positive (IMediaShare_com.dll) was excluded as unrelated. The remaining 62 keyboard-relevant logical files include 50 localized keyboard settings MUI files and the DLMNotification executable; 50 are newly recorded compared with the original 12. The English settings resource previously observed remains identical to the retained reference.
- The 1020's keyboard-CPL DLMNotification executable imports CoreUI.dll. The 950's corresponding executable imports CoreMessaging and CoreUIComponents, consistent with the later input/control-panel dependency evidence. These are actual static dependency observations, not proof of a particular notification or download behavior.

The updated evidence audit contains **176** distinct era/path/hash observations (42 WP7.8, 13 Lumia 520, 62 Lumia 1020, 12 Lumia 930, 13 Lumia 640, 12 Lumia 950, 22 1709 emulator). All 24 previously selected 950/1020 logical payloads were reread and matched without conflicts, and no new vendor binary, dictionary, localized strings or waveform is emitted by the analysis or incorporated in the Android app. The extra settings localization resources justify preserving locale-aware design, but do not disclose layout or prediction behavior for each locale. The input framework and predictive algorithm remain assessed through the documented interface, screenshots and release-specific evidence rather than reconstructed from proprietary executables.


## 1.1.22 follow-up — Windows 10 Mobile gutter calibration

The maintainer provided .21 screenshots from Xiaomi: in the W10M profile the key gutter is approximately 5 px with a 92 px top-row pitch (about 5.4%); WP8.1 has visibly more separation, approximately 12–13 px at the same pitch. The renderer uses a 0.055 pitch fraction for Windows 10 Mobile and 10/72 for WP8.1, consistent with those observations. The 2015 [Lumia 950 manufacturer user manual](https://files.customersaas.com/files/Microsoft_Lumia_950_User_Manual.pdf), p. 50, contains a schematic of the four rows, including the cursor nub at a lower-row junction. Rendering that page at 700 dpi and measuring the ten gray top-row faces gives a 56–57 px pitch, 50–51 px face width and a 5–6 px gutter (about 9–11% of pitch). The row pitch is 100 px and face height about 94 px. This is a diagram, not a pixel-perfect device screenshot; it supports a provisional 0.10 horizontal-gap fraction on W10M 1511/1709 while preserving the existing WP8.1 default. No exact source constants or visual assets are copied. A future actual unthemed stock-device screenshot should be used to refine height, strip and typography if necessary.

Custom English letter arrangements (including opt-in standard Colemak) are a separate feature, saved per keyboard era. Tap output, physical letter positions, swipe key centers and weighted typo adjacency use the selected letter arrangement, rather than relabeling the historical grid. Legacy global preference values remain a read-only fallback to preserve existing upgrades; current mode adjustments are saved independently. The original QWERTY rows and other language layouts remain the default. Full PC retains its dedicated function-row mapping. Offline context candidates can look back up to six previous words, respect punctuation/newline boundaries, and retain bounded field-local learning. This is independent prediction, not the Microsoft Word Flow implementation.

Host QA: 1,004 regression tests passed including custom-layout output, Colemak geometry, switch-back to QWERTY, correction adjacency, six-word context, and 69/69 normal and 115/115 harsh synthetic swipe top-three trials. Both Android editions' Kotlin sources compiled against SDK 34. An Android SharedPreferences interface fixture checked profile isolation, migration, resetting and correction layout. Physical input behavior and real-device latency remain unverified. The signed public 1.1.21 release is unchanged.

## 1.1.22 functional follow-up — measured Windows 10 Mobile sizes, gestures and context

This pass deliberately distinguishes the full verified Lumia 950 10586 firmware and 1709 emulator resource evidence in §§7–8 from visual/interaction observations made on contemporary hardware. The 2015 Lumia 950 [three-size comparison by Mark Guim](https://www.windowscentral.com/lumia-950-and-950-xl-change-keyboard-size) provides three direct screen captures at an identifiable date (25 November 2015 in the browser content). Unlike the schematic in the manufacturer guide, these are a real-device visual reference. The published 2048×1202 JPEG SHA-256 is 8894de897ac2982ae97a717b9f637b79b7ac62ccfd0fcf82e126fa396cd8e951. Only measurements are retained, no photograph or screenshot is bundled.

| Reference | top-row pitch (source image px) | face / gap (px) | occupied width relative to large | row pitch / occupied width |
|---|---:|---:|---:|---:|
| Small | 56.0 | 48–49 / 7–8 | 560/677 = .827 | ≈ .151 |
| Medium | 61.4 | 54–55 / 6–8 | 614/677 = .907 | ≈ .151 |
| Large (stock default) | 67.7 | 60–61 / 7–8 | 1.000 | 102/677 = .151 |

The top-row gaps remain approximately constant in screen pixels across size choices; a normalized gutter near 0.10 of the large-mode pitch fits this specimen. The medium and small profiles center the narrower letter grid and preserve that reference gutter. Height scales with occupied width, with Android accessibility clamps and an independent user height override. The dedicated size selector affects the flat W10M profiles, not WP7/8.1 or modern skins. Strip height uses active screen width, not the shrinking grid. User-reported .21 WP7 and 8.1 appearance remains unchanged. No actual 1709 physical screenshot was compared; the 1709 profile shares the W10M family candidate dimensions pending a device reference.

URL-field bottom row from the same Large capture: &123 (1.5 units), smiley (1.0), .com (1.5), space (3.0), period (1.5), return (1.5). The .com suffix key replaces comma rather than the smiley. This is implemented specifically for W10M URL/email input; long-hold alternatives .org, .edu, .net remain. The source [2015 hands-on gesture guide](https://www.windowscentral.com/11-keyboard-tips-help-type-faster-windows-10-mobile) and Microsoft's [Word Flow tips](https://blogs.windows.com/devices/2015/09/07/swipe-and-send-part-2-more-keyboard-tips-for-windows-phone/) substantiate tap/hold and gesture roles:
- Letters held for accent alternatives; use the selected letter's alternate mapping after custom layout changes.
- Held period/punctuation and URL suffixes open an alternate popup; selection is made by sliding/releasing. Shift tap/double-tap/hold support single shift and locked capitals.
- WP8.1/Update 2 and W10M now support a temporary &123 symbol glide: move to a number or punctuation and lift to commit exactly one symbol, returning to alpha; cancel/outside/extra-pointer does not commit. Plain &123 tap still switches pages. W10M hold offers keyboard placement, settings and retained independent number pad utility. WP7/8.0 remain tap-first; no newer Word Flow feature is attributed to them.
- W10M cursor nub is independent of the spacebar. Multi-language space swipe still switches language; held vertical drag moves the keyboard, while explicitly chosen cursor mode remains available. Movement is cumulative in screen coordinates and release persists one adjustment; cancel restores it. Held edge-repeat now exclusively owns cursor dispatch: raw drag samples rebase position without emitting or banking steps while repeat is active, then direct drag resumes after exit. These are independent Android behavior implementations, not reverse-executed vendor code.
- Modern screenshot access distinguishes full/selected-only/denied under Android privacy permission rules. Full access permits bounded existing watcher; partial/denied shows a dismissible picker hint when the strip is otherwise empty, with no read of unselected images, no permission bypass, and no effect in passwords/credentials/autofill or Legacy. The picker grants access only to the image selected. Screenshot detection on the Xiaomi is still to be physically verified.

### Offline prediction and swipe evaluation

The new English Modern aggregate context model uses Tatoeba's CC BY 2.0 France English export, not Microsoft predictions and not personal typing. See docs/CONTEXT-MODEL-ATTRIBUTION.txt and docs/CONTEXT-MODEL-AUDIT.json. The pipeline processed 2,044,152 rows, normalized-deduplicated to 2,043,841, trained on 2,023,648 sentences with a digest-separated held-out partition. It stores 129,864 contexts spanning one through five prior words, 553,750 aggregate continuation pairs, 5,674,004 bytes. Raw source sentences and usernames are not packaged. Model is read-only memory-mapped, backed off by longest matching history, bounded to core vocabulary. Existing six-word field-local learning stays bounded and ephemeral; user learning setting and secure-field gates remain. Model is used for manual next-word and prefix completion and as limited swipe tie-break evidence, not auto-committing predictions.

15,003 held-out valid-token events without prefix: unigram top-1 787 (5.25%), context + unigram backoff top-1 3,263 (21.75%), top-3 5,502 (36.67%). With a single typed letter: baseline 2,471/14,456 (17.09%), contextual 6,595/14,456 (45.62%); with two typed letters: baseline 3,727/11,636 (32.0%), contextual 5,674/11,636 (48.76%). These are corpus tests with a fixed fallback and vocabulary restriction, not measurements of Android user accuracy. A mapped JVM benchmark looked up 4,500 contexts with no private text.

Swipe development used 160 English words and separately generated normal/fast/rough paths. Selected a more geometry-dominant, bounded-offset, elastic template score based only on the development partition. Candidate shortlist remains bounded; a small language score resolves shape ties. English only receives the tuned weights (non-English defaults preserved until independently evaluated); the selected custom English layout supplies actual centers. Independent 300-word/900-trace held-out results for grid, real W10M row pitch ratio and Colemak:

| Geometry | Baseline normal / fast / rough top-1 | New normal / fast / rough top-1 | New combined top-1 / top-3 |
|---|---|---|---|
| equal grid | 243 / 186 / 130 (each /300) | 288 / 246 / 188 | 722/900 (80.2%) / 810/900 (90.0%) |
| W10M/8.1-like y:same x pitch 1.51 | 257 / 212 / 164 | 289 / 257 / 221 | 767/900 (85.2%) / 839/900 (93.2%) |
| Colemak, y ratio 1.51 | 234 / 192 / 134 | 282 / 243 / 176 | 701/900 (77.9%) / 809/900 (89.9%) |

Normal synthetic first-choice exceeded 90% with both QWERTY and Colemak. The full noisy mixture and real fingers have not reached/verified the 90% target. No user typing captured. Baseline and candidate test logs retained. This pass does not claim exact historical behavior, measured original runtime timings or human accuracy.


An additional held-out 400-word sentence-context swipe comparison with realistic row pitch used the digest-reserved corpus partition; no raw sentences or typing logs are distributed. Without context versus with context, normal top-1 was 386/400 → 391/400 (97.75%), fast 362/400 → 371/400 (92.75%), and rough 314/400 → 334/400 (83.5%). Combined 1,096/1,200 = 91.33% first-choice with context, versus 1,062/1,200 = 88.5% without. Context result depends on common vocabulary and this synthetic trace generator, not a 90% human-use claim. Top-three context results 400, 391, and 367 of 400. The harder random-word and Colemak suites above remain separate acceptance checks.


### 1.1.22 maintainer device feedback (27 December 2026)
Automatic screenshot detection was confirmed after full photo access was granted. The tested candidate still has gallery return, automatic voice selection, theme accent carryover and number-pad space label overlap issues. These are known issues, not evidence of physical Windows Phone interaction parity. The user approved publication of this exact tester with known issues disclosed; subsequent fixes and deeper interaction research are separate.
