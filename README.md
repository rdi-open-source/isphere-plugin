# iSphere

Plug-in for IBM's Rational Developer for i 9.6.0.13+.

## Description

iSphere is an open source plug-in for IBM's Rational Developer for i 9.6.0.13+. It delivers high quality extensions to improve developer productivity.

IBM's current Eclipse based Integrated Development Environment (IDE) is a huge step beyond SEU, but it still lacks features available only on the green screen. That is where the iSphere Project comes into play, filling in those gaps.

Further information about iSphere is available on the [iSphere Web Site](https://rdi-open-source.github.io/isphere/).

Please refer to the [iSphere Version History](<https://rdi-open-source.github.io/isphere/files/iSphere for RDi 9.6.0.13+.pdf>) document to find out which operating system release is required for installing the iSphere library.

## Features

* Message File Editor for editing message file descriptions within a message file.
* Binding Directory Editor for editing binding directory entries within a binding directory.
* Data Area Editor
* User Space Editor
* Export of data areas and user spaces to PC files, editing PC files in a local tab and saving them to the IBM i
* Compare/Merge Editor for comparing/merging source physical file members.
* Compare/Merge Editor for comparing/merging stream files.
* Message File Compare Editor for comparing message files.
* Comparing & Synchronizing Source Members
* Comparing & Synchronizing Stream Files
* An extremely fast search feature for searching source files. Searching a member filter in the Remote Systems Explorer with iSphere Source File Search is about 60 times faster than searching with the original RSE Search.
* An extremely fast search feature for searching message files.
* An extremely fast search feature for searching stream files.
* Data Area Monitor/Viewer
* User Space Monitor/Viewer
* Data Queue Monitor/Viewer
* Message Subsystem/Message Monitor
* A spooled file subsystem with the ability to open spooled files in Text, HTML and PDF format.
* Job Log Explorer
* Journal Explorer
* Job Trace Explorer
* Display Module View
* Decorators for objects in the RSE tree view
* RSE Filter Management to export/import some or all filters to/from a repository
* RSE Command Management to export/import some or all compile commands to/from a repository
* RSE User Action Management to export/import some or all user actions to/from a repository
* LPEX Task Tags for marking positions in your source like TODO, FIXME ...
* 5250 Emulator

## Installation

1. Select **Help > Install New Software...** in RDi.
2. Enter the update site `https://rdi-open-source.github.io/isphere/update-site/eclipse/rdi8.0/` and select the features of iSphere.
3. Finish the wizard and restart RDi.

Then install the iSphere library on the IBM i, see [Install iSphere Library](https://rdi-open-source.github.io/isphere/help/html/install/install_library.html) in the help.

## Usage

How to use iSphere is described in the [help](https://rdi-open-source.github.io/isphere/help/). It is part of the plug-in as well: **Help > Help Contents > iSphere** in RDi.

## Credits

Thank you to all the people that helped translating iSphere.

Please find the list of contributors on the [iSphere Web Site](https://rdi-open-source.github.io/isphere/).

## Liability

This software is free and provided without warranty. You use it at your own risk: test it with non-critical data first, and back up your data before you use it. The [license](LICENSE) applies in addition.

## See Also

* [iSphere Update Site](https://github.com/rdi-open-source/isphere)
