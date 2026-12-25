# Smart Hiscores

A redesigned, native-style **Hiscores** panel for **Old School RuneScape (RuneLite)** that brings complete account insights, real boss drop profit, Combat Achievements, Pets, Quests, Diaries, and efficiency metrics directly into your sidebar.

<p align="center">
  <a href="#configuration">
    <img src="https://img.shields.io/badge/Configuration-Plugin%20Settings-4c8bf5?style=for-the-badge" alt="Configuration" />
  </a>
  <a href="https://github.com/ezequielmdev/smart-hiscores">
    <img src="https://img.shields.io/badge/Repository-GitHub-24292e?style=for-the-badge&logo=github" alt="Repository" />
  </a>
  <a href="https://discord.gg/wc5PMpaKDV">
    <img src="https://img.shields.io/badge/Discord-Join%20Server-5865F2?style=for-the-badge&logo=discord&logoColor=white" alt="Discord" />
  </a>
</p>

---

## Features

- **Native 3-Column Skills Grid (First Section)**
  - Displays all 24 skills in the classic OSRS order with real skill icons.
  - Shows **virtual levels (100–126)** automatically, highlighted in **green** for 99+ and **red** below 99.
  - Displays exact **Combat Level**, **Total Level**, and **Total XP**.

- **Automatic Account Type Detection**
  - Searching any username automatically detects and switches between **Normal**, **Ironman**, **Hardcore Ironman**, and **Ultimate Ironman**.

- **Complete Account Summary Card**
  - **Country Flag** before the player's name (when set on Wise Old Man).
  - **Combat Achievements Rank** with official tier icon and exact task count (`X / 655`).
  - **Collection Log** count (`X / 1,738`).
  - **Current Clan** with clan role and banner/avatar.
  - **Real Profit** (verified Collection Log drops priced with live GE values) alongside **Expected Profit** (based on boss KC).
  - **EHB** (*Efficient Hours Bossed*), **EHP** (*Efficient Hours Played*), and **Time to Max** (displays **Maxed** when all 24 skills are 99).
  - **Quests Completed** (official quests, with Quest Points on hover) and **Achievement Diaries Completed**.
  - **Latest Drop** & **Latest Combat Achievement** with item/tier icons and dates.

- **Collapsible Breakdowns**
  - **Combat Achievements** by tier (*Easy* through *Grandmaster*).
  - **Achievement Diaries** across all 12 regions.
  - **Verified Rare Drops** sorted by Grand Exchange value.
  - **Pets** grid displaying every obtained pet icon and count.
  - **Account Progress** bars for Max Cape, Combat Achievements, Collection Log, Pets, Quests, and Diaries.

- **Categorized Bosses Grid**
  - Groups all bosses into collapsible categories (**Raids** including *The Fractured Archive*, **Endgame & Challenges** including *Doom of Mokhaiotl* Delve, **Desert Treasure II**, **God Wars Dungeon**, **Wilderness**, **Slayer Bosses**, and **Other Bosses**).
  - Displays full exact KC alongside per-boss profit (`KC + GP`, `GP Only`, or `KC Only`), sorting by **Profit**, **KC**, or **A–Z**, quick boss name filter, **Hide `--`** toggle, and **1v1 Comparison** against your own account.

- **Right-Click `Smart Lookup` Everywhere**
  - Available when right-clicking players in the game world, **Friends List**, **Ignore List**, **Clan Chat**, **Guest Clan**, **Friends Chat (CC)**, **Chatbox**, and **Private Messages**.

---

## Configuration

Open the **Smart Hiscores** plugin settings (gear icon in RuneLite) to customize:

| Setting | Description | Default |
| --- | --- | --- |
| **Enable RuneProfile API (Real Drops & CA)** | Opt-in toggle to load verified Collection Log drops, Combat Achievements, Pets, Quests, Diaries, Clan, and Latest Activity from `api.runeprofile.com`. | Off (Opt-in) |
| **Enable Wise Old Man API (EHB, EHP & TTM)** | Opt-in toggle to load exact EHB, EHP, Time to Max, Country Flag, and Clan avatar from `api.wiseoldman.net`. | Off (Opt-in) |
| **Hide unranked bosses** | Hide bosses with `--` (0 KC) by default. | Off |
| **Sort bosses by highest KC** | Start with a flat boss list sorted by KC instead of grouped categories. | Off |
| **Show Account Progress bars** | Show the Account Progress completion bars section. | On |
| **Show 'Smart Lookup' menu** | Add `Smart Lookup` to player, friends, clan, CC, and chatbox right-click menus. | On |
| **Hide default 'Lookup' menu** | Hide RuneLite's default Hiscores `Lookup` option from right-click menus. | Off |
| **Auto-load own account on login** | Automatically load your own profile with live session tracking on login. | On |

> **Privacy Notice:** External integrations (**RuneProfile** and **Wise Old Man**) are strictly opt-in and disabled by default. Enabling them submits requests (including your IP address) to those third-party services.

---

## Support & Community

- **GitHub Repository:** https://github.com/ezequielmdev/smart-hiscores
- **Discord Server:** https://discord.gg/wc5PMpaKDV
