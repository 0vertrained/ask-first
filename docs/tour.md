# Fifteen minutes with Ask First

Start it, use it, change one thing, break one thing. You need Docker and nothing else.

## 1. Start it (2 minutes)

```bash
docker compose up --build --wait
```

Open http://localhost:4100. You are Owen in London, and nothing is on yet.

## 2. Use it (4 minutes)

1. Point at the lines under "What the server sent". Each one lights up its part on the screen. That
   list is all the page knows.
2. Press "Save my answers" without answering. The page doesn't fill in an answer for you.
3. Say no twice and save. Look at "What is stored about Owen": two rows, with the words he saw.
4. Open "Your privacy choices", change both to yes and save. Saying yes took as many presses as no.
   The old rows are still there.
5. Be Carmen. She lives in California, so nothing stops her, and both are on until she says no. Turn on
   "Browser asks not to share data". The footer now says that her opt-out was honored, and the record
   has a no that came from the browser.
6. Be Theo. He is a child, so nobody asks him anything.
7. Switch to "A TV" and use the remote. The switch rests in the middle, so yes and no are both one
   press away.
8. Scroll down to the five crooked screens and set one straight.

## 3. Ask the server yourself (2 minutes)

Open http://localhost:4100/graphiql and run this:

```graphql
{
  screen(name: CHOICES) {
    testGroup
    presses { yes no }
    parts { __typename inWords }
  }
  settings { purpose on why }
}
```

Take a field away or add one, and the answer changes with it. Add `ticket`, and the server writes down that
it asked you this. The TV never asks for `presses`, so it never gets them.

## 4. Change one thing: new words (4 minutes)

Say the lawyers want a clearer question about ads. People have answered to version 1, so version 1
stays, and the new words become version 2.

```bash
cp -R server/src/main/resources/words/1 server/src/main/resources/words/2
```

In `server/src/main/resources/words/2/en.yaml`, find this line:

```yaml
    question: "May we tell our ad partners what you watch?"
```

and change it to:

```yaml
    question: "May we tell our ad partners which films you watch?"
```

Build it again:

```bash
docker compose up --build --wait
```

The build stops and says why at the end: there are new words, and nobody has published them. It gives you
three lines, one for each language. Add them to `server/src/test/resources/published-words.txt`, without the
number that Docker puts in front of each, and run the command again.

Now be Owen. He is asked again, but only about ads, and he reads why. The question about buttons still
says the same, so his answer to it still counts. In the record, his old answers keep the old words.

If you had left the TV open, it would still show the old question. A yes there isn't taken, and the TV gets
the new words. A no would still count.

## 5. Break one thing: a louder yes (3 minutes)

In `server/src/main/java/askfirst/screens/ScreenBuilder.java`, find this line:

```java
                .yes(new Option(q.yes(), Weight.PLAIN, picked == Answer.YES))
```

Change `PLAIN` to `STRONG` and build again. The build stops at the fairness check, with the screen and
the rule it breaks. No image is made, and the old server keeps running.

Change it back.

## 6. Meet the server of tomorrow (1 minute)

```bash
SPRING_PROFILES_ACTIVE=next docker compose up --wait
```

This server sends a kind of part that neither the page nor the TV has ever heard of. Both show its
sentence instead, and everything else still works. The list on the right calls it Facts.

## Put it back

```bash
git restore server
rm -r server/src/main/resources/words/2
docker compose down
```

The next time, the server refuses to start, because people were asked with words that are gone, and an
answer without its question proves nothing. `docker compose logs app` says so. `make forget` throws the
record away, and then it starts again.
