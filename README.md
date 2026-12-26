# Ask First

Before a company may use somebody's data, it often has to ask. Here the server decides what to ask each
person, and it refuses to send a screen on which no is harder than yes.

![The demo page. Owen in London is asked two questions. The screen hangs on a nail with a spirit level in its frame, and beside it is the list of parts the server sent.](docs/pictures/web.png)

This is a project for learning. Halfmoon, the streaming service in it, doesn't exist, and everybody in it
is made up. It isn't legal advice.

## Run it

You need Docker.

```bash
docker compose up --build
```

Then open http://localhost:4100. The first build downloads Java, Node and their libraries.
[docs/tour.md](docs/tour.md) shows you around in fifteen minutes.

## What it shows

**The server decides, the client draws.** The server looks at where somebody lives, whose profile it is,
their language, their test group and what they said before. Then it sends a list of parts: heading, text,
choice, button, link. The client doesn't know a single rule.

**One server, two clients.** The web page is written in React. The TV is 200 lines of plain TypeScript,
works with the arrow keys of a remote, and needed no change on the server.

![The same questions on a TV. The first answer is no, the second switch still rests in the middle.](docs/pictures/tv.png)

**An unfair screen is refused.** These five break one rule each, so they hang crooked. The second one has
been set straight.

![Five refused consent screens hanging crooked on a wall, each with the reason and the source of the rule.](docs/pictures/refused.png)

## How a screen gets to a person

```mermaid
flowchart LR
    ask["screen(name: OPENING)"] --> who["Who is asking?<br/>Their cookie and their<br/>browser's signal"]
    who --> rules["What holds for them?<br/>rules.csv and their<br/>earlier answers"]
    rules --> build["Put the parts together<br/>in their language and<br/>their test group"]
    build --> check{"Is no as easy<br/>as yes?"}
    check -->|yes| web["Web"]
    check -->|yes| tv["TV"]
    check -->|no| refuse["Refused, with<br/>the reason"]
```

The API is GraphQL, built with [DGS](https://netflix.github.io/dgs/), Netflix's open source framework for
Spring Boot. One file, [screens.graphqls](server/src/main/resources/schema/screens.graphqls), is the
contract. The Java types and the TypeScript types are both made from it, so neither side compiles when it
no longer fits.

## The rules

[rules.csv](server/src/main/resources/rules.csv) has one row for each region, kind of profile and purpose.
When a law changes, a row changes.

| | Grown-up | Child | Taken from |
|---|---|---|---|
| EU | Off until they say yes | Never asked, always off | [GDPR](https://eur-lex.europa.eu/eli/reg/2016/679/oj) Art. 4(11), 7 and 8, [ePrivacy Directive](https://eur-lex.europa.eu/eli/dir/2002/58/2009-12-19) Art. 5(3) |
| UK | Off until they say yes | Never asked, always off | UK GDPR [Art. 4(11)](https://www.legislation.gov.uk/eur/2016/679/article/4), [7](https://www.legislation.gov.uk/eur/2016/679/article/7) and [8](https://www.legislation.gov.uk/eur/2016/679/article/8), [PECR](https://www.legislation.gov.uk/uksi/2003/2426/schedule/A1) |
| California | On until they say no | Never asked, always off | [Civil Code](https://cppa.ca.gov/pdf/20260101_ccpa_statute.pdf) 1798.120, [CCPA regulations](https://cppa.ca.gov/regulations/pdf/ccpa_regs_coic.pdf) 7025 and 7026 |
| Anywhere else | Off until they say yes | Never asked, always off | Our choice. Where we know no rule, the strictest one holds |

- **The browser can say no.** Some browsers send [Global Privacy Control](https://www.w3.org/TR/gpc/) with
  every request. In California that is a valid no to sharing data. It counts for the account and not just
  for that browser, it stays when the signal is gone, and people have to see that it was followed. So the
  server stores it like any other no, and the footer says it, also on the TV.
- **New words, new question.** When the words of a question change, an old yes no longer counts and the
  person is asked again. An old no in California stays a no. New words can only switch something off.
- **Stricter than the law in one place.** Since February 2026 the UK allows counting for statistics
  without a yes, if people are told and can object. This project still asks.

[rules-expected.csv](server/src/test/resources/rules-expected.csv) says by hand what each row should lead
to, and a test holds the two against each other.

## What the server refuses

| Refused | Taken from |
|---|---|
| An answer that is marked before the person picked it | GDPR recital 32, [EDPB report on cookie banners](https://www.edpb.europa.eu/system/files/2023-01/edpb_20230118_report_cookie_banner_taskforce_en.pdf) point 10 |
| A yes without a no on the same screen | CCPA regulations 7004(a)(2)(B) and (C), EDPB report point 8 |
| A no that takes more presses than a yes | CCPA regulations 7004(a)(2)(A) and (C) |
| A no that stands out less than a yes | CCPA regulations 7004(a)(2)(D) |
| A "maybe later" where the no should be | CCPA regulations 7004(a)(2)(B) |

The check runs twice. Every build sends all the screens there can be through it, 11,376 combinations
of region, profile, language, test group, earlier answers and browser signal, and one unfair screen stops
the build. Then every screen goes through it once more right before it is sent.

The server knows what a screen means, but not how it looks. So another test opens the screens in a real
browser and measures both answers, in three languages, on a phone, a laptop and a TV. The first time it
ran, no was two pixels narrower than yes, because the line between them was drawn as part of no. Now the
line belongs to neither.

On the TV the switch rests in the middle until somebody moves it. If the remote started on yes, no would
take one press more.

## The record

Every answer is a row that says what was asked, in which version of the words, in which language, under
which rules, in which test group, on which client and when.

![The record of Carmen in California: a no that came from her browser and a yes from the web page.](docs/pictures/record.png)

- **Rows are only added.** The server signs in to PostgreSQL as a user that may add and read answers. It has
  no right to change or delete one, and a test tries.
- **Sending twice counts once.** Each screen carries an id, and the database takes one row for each id and
  purpose. A test loses the server's reply, presses save again and finds one set of answers.
- **Published words never change.** A checksum guards every version, because "yes to version 1" means
  nothing if version 1 can change afterwards.
- **People can see and take along** everything that is stored about them.

## An old client meets a new server

Nobody can update every TV. So each part can also say itself in plain words. When the server sends a kind
of part that a client has never heard of, the client shows those words, and everything else still works. A
test runs today's clients against a server that is one version ahead. Another check stops the build when
the schema loses something that released clients ask for.

## The test

Two ways of asking run side by side. Group A gets the short question and finds the details behind a link.
Group B reads three lines about what changes before answering.

The test doesn't ask which one gets more yes, because a screen that talks people into it would win that. It
asks after which one fewer people change their mind within 30 days. The view `test_result` in the database
counts that. With six made-up people there is no result to show.

## Tests

```bash
make test
```

| Where | What | Tests |
|---|---|---|
| Server | Rules, fairness, words, groups. Part of every build | 39 |
| Server and PostgreSQL | The record, the same submit twenty times at once, the API over HTTP | 21 |
| Client | Types, schema, unknown parts, and a limit on JavaScript: 74.5 kB of 80 for the web page, 3.4 kB of 4 for the TV | 4 |
| Both clients in a browser | Answering, taking back, equal looks, remote, keyboard, accessibility with axe, old client | 61 |

## What is missing

This is one person's project on one laptop.

- There is no real sign in. You pick a person from a list, and a cookie names them.
- axe finds what a machine can find. Nobody has tried the screens with a screen reader or a real TV.
- It has never run under load, and nothing here says how fast it is.
- The German and Spanish words were not checked by a lawyer, and neither were the English ones.
- The words of a published version stay forever, so a typo needs a new version, and people are asked again.
- GraphiQL is open to everybody at `/graphiql`, to try queries. In production it would be off, and the server
  would only take queries it knows.
- When somebody deletes their account, the link between the person and the record would have to go, and the
  record stay. That isn't built.
- Parents can't answer for their child. The child is simply never asked.

## Made with

Java 25, Spring Boot 4.2.1, DGS 12.2.0, PostgreSQL 18.7, React 19.3.1, TypeScript 7.1.2, Vite 8.4.6,
Playwright 1.66.1 and axe 4.14.1. The typeface is Atkinson Hyperlegible Next from the Braille Institute,
because nobody can agree to something they can't read.
