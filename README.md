# Ask First

Before a company may use somebody's data, it often has to ask. Here the server decides what to ask each
person, and it refuses to send a screen on which no is harder than yes.

![The demo page. Owen in London is asked two questions. The screen hangs on a nail with a spirit level in its frame, and beside it is the list of parts the server sent.](docs/pictures/web.png)

This is a project for learning. Halfmoon, the streaming service in it, doesn't exist, and everybody in it
is made up. It isn't legal advice.

## Run it

You need Docker with Compose 2.24 or newer.

```bash
docker compose up --build
```

Then open http://localhost:4100. The first build downloads Java, Node and their libraries.
[docs/tour.md](docs/tour.md) shows you around in fifteen minutes.

![A short clip: a screen is hung up and swings level, two answers are saved, the same answers appear on the TV, and a crooked screen is set straight.](docs/pictures/ask-first.gif)

## What it shows

**The server decides, the client draws.** The server looks at where somebody lives, whose profile it is,
their language, their test group and what they said before. Then it sends a list of parts: heading, text,
choice, button, link. The client doesn't know a single rule.

**One server, two clients.** The web page is written in React. The TV is about 200 lines of plain
TypeScript, works with the arrow keys of a remote, and needed no change on the server.

![The same questions on a TV. The first answer is no, the second switch still rests in the middle.](docs/pictures/tv.png)

**An unfair screen is refused.** These five break one rule each, so they hang crooked. The second one has
been set straight.

![Five refused consent screens hanging crooked on a wall, each with the reason and the source of the rule.](docs/pictures/refused.png)

## How a screen gets to a person

```mermaid
%%{init: {"flowchart": {"nodeSpacing": 36, "rankSpacing": 30, "wrappingWidth": 460}}}%%
flowchart TB
    who["<b>Who is asking?</b> Their cookie and their browser's signal"]
    rules["<b>What holds for them?</b> rules.csv and their earlier answers"]
    build["<b>Put the parts together,</b> in their language and their test group"]
    check(["<b>Is no as easy as yes?</b>"])
    who --> rules --> build --> check
    check -->|yes| ticket["Write down what is asked, and hand out a ticket"]
    check -->|no| refuse["Refused,<br>with the reason"]
    ticket --> web["The web page draws it"]
    ticket --> tv["The TV draws it"]
```

An answer has to name the ticket of the screen it came from.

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
- **New words, new question.** When the words of a question change, an old yes no longer answers it. In the
  EU and the UK it goes off and the person is asked again. In California it is on, like for anybody who
  hasn't answered. A no stays a no everywhere. And when somebody says yes on a screen that has been open
  since before the change, that yes isn't taken and they get the new words. A no is taken from any screen.
- **Stricter than the law in one place.** Since February 2026 the UK allows counting for statistics
  without a yes, if people are told and can object. This project still asks.

[rules-expected.csv](server/src/test/resources/rules-expected.csv) says by hand what each row should lead
to, and a test holds the two against each other.

## What the server refuses

| Refused | Taken from |
|---|---|
| An answer that is marked before the person picked it | GDPR recital 32, [EDPB report on cookie banners](https://www.edpb.europa.eu/system/files/2023-01/edpb_20230118_report_cookie_banner_taskforce_en.pdf) point 10 |
| A yes without a no on the same screen | CCPA regulations 7004(a)(2)(C), EDPB report point 8 |
| A no that takes more presses than a yes | CCPA regulations 7004(a)(2)(A) and (C) |
| A no that stands out less than a yes | CCPA regulations 7004(a)(2)(D) |
| A "maybe later" where the no should be | CCPA regulations 7004(a)(2)(B) |

The check runs twice. Every build sends all the screens there can be through it, 22,680 combinations of
region, profile, language, test group, browser signal and history of answers, and one unfair screen stops
the build. Then every screen goes through it once more right before it is sent. A question can't even be
written down without a no, because the contract has a field for each. And a kind of part that the check has
never seen isn't sent at all, until somebody has decided how it could be unfair.

The server knows what a screen means, but not how it looks. So another test opens the screens in a real
browser and measures both answers, in three languages, on a phone, a laptop and a TV.

On the TV the switch rests in the middle until somebody moves it. If the remote started on yes, no would
take one press more.

## The record

Every answer is a row that says what was asked, in which version of the words, in which language, under
which rule, in which test group, on which client and when.

![The record of Carmen in California: a no that came from her browser and a yes from the web page.](docs/pictures/record.png)

- **The server doesn't take the client's word for it.** When it hands out a screen with a question, it
  writes down what the screen asks and gives it a ticket. An answer without a ticket is refused, and so is
  one with somebody else's. So every answer of a person leads back to a screen that passed the check.
- **Rows are only added.** The server signs in to PostgreSQL as a user that may add and read. It has no right
  to change or delete, and a test tries. The tables are made by a separate step, and only that step knows
  the password of their owner.
- **Sending twice counts once, and a changed mind counts too.** The same answers sent again carry the same
  id, and the database takes one row for each person, id and question. Other answers get a new id. The tests
  lose the server's reply and then press save again, once with the same answers and once with others.
- **Published words never change.** Every build compares them with their checksums, because "yes to version
  1" means nothing if version 1 can change afterwards.
- **People can see their answers and download everything** that is stored about them.

## An old client meets a new server

Nobody can update every TV. So each part can also say itself in plain words. When the server sends a kind
of part that a client has never heard of, the client shows those words, and everything else still works. A
test runs today's clients against a server that is one version ahead. Another check stops the build when
the schema loses something that released clients ask for.

## The test

Two ways of asking run side by side. Group A gets the short question and finds the details behind a link.
Group B reads three lines about what changes before answering.

The test doesn't ask which one gets more yes, because a screen that talks people into it would win that. It
asks after which one fewer people change their mind, and whether one of them makes more people leave
without an answer. Everybody gets the same 30 days, counted from the first time they were asked. The view
`test_result` in the database counts that. With six made-up people there is no result to show.

## Tests

```bash
make test
```

| Where | What | Tests |
|---|---|---|
| Server | Rules, fairness, words, groups, old screens. Part of every build | 53 |
| Server and PostgreSQL | The record, the same submit twenty times at once, answers for somebody else, the API over HTTP | 27 |
| Client | Types, schema, unknown parts, lost replies, and a limit on JavaScript: 74.8 kB of 80 for the web page, 3.6 kB of 4 for the TV | 7 |
| Both clients in a browser | Answering, taking back, equal looks, remote, keyboard, two tabs, accessibility with axe, old client | 68 |

## What went wrong first

- The first time the browser measured both answers, no was two pixels narrower than yes. The line between
  them was drawn as part of no. Now it belongs to neither.
- People were split into test groups with CRC32. The next test would have split them into exactly the same
  halves. Now it is SHA-256, and a test looks at two splits together.
- The id for a browser's no could be guessed, and somebody else could have used it up first. Then that no
  would have been dropped without a word. Now ids only count within one person.
- A TV that still showed old words could have turned a no back into a yes.

## What is missing

This is one person's project on one laptop.

- There is no real sign in. You pick a person from a list, and a cookie names them.
- axe finds what a machine can find. Nobody has tried the screens with a screen reader or a real TV.
- It has never run under load, and nothing here says how fast it is.
- The German and Spanish words were not checked by a lawyer, and neither were the English ones.
- The words of a published version stay forever, so a typo needs a new version, and people are asked again.
- The server doesn't know what a client can draw. A new kind of question would reach an old client as a
  sentence nobody can answer, so clients would first have to say what they know.
- GraphiQL is open to everybody at `/graphiql`, to try queries. In production it would be off, and the server
  would only take queries it knows.
- When somebody deletes their account, the link between the person and the record would have to go, and the
  record stay. That isn't built.
- Parents can't answer for their child. The child is simply never asked.

## Made with

Java 25, Spring Boot 4.2.1, DGS 12.2.0, PostgreSQL 18.7, React 19.3.1, TypeScript 7.1.2, Vite 8.4.6,
Playwright 1.66.1 and axe 4.14.1. The typeface is Atkinson Hyperlegible Next from the Braille Institute,
because nobody can agree to something they can't read.
