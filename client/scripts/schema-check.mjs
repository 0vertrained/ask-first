// Clients that are already out there were built against released-schema.graphqls and can't be changed
// any more, least of all the ones on a TV. So the server may add to the schema and never take away.
import { readFileSync, readdirSync } from 'node:fs'
import { BreakingChangeType, buildSchema, findBreakingChanges } from 'graphql'

const folder = '../server/src/main/resources/schema/'
const now = readdirSync(folder).map((file) => readFileSync(folder + file, 'utf8')).join('\n')
const released = readFileSync('released-schema.graphqls', 'utf8')

const breaking = findBreakingChanges(buildSchema(released), buildSchema(now))
for (const change of breaking) {
  console.error(`This would break clients that are already out there: ${change.description}`)
}
if (breaking.length > 0) process.exit(1)
console.log(`Schema: every released client still works (${Object.keys(BreakingChangeType).length} kinds of breaking change looked for)`)
