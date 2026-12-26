import type { CodegenConfig } from '@graphql-codegen/cli'

// TypeScript types for every query, made from the server's own schema. If the two no longer fit
// together, the client doesn't compile.
const config: CodegenConfig = {
  schema: '../server/src/main/resources/schema/*.graphqls',
  documents: 'src/**/*.graphql',
  generates: {
    './src/generated/': {
      preset: 'client',
      presetConfig: { fragmentMasking: false },
      // Queries stay plain strings, so no GraphQL library ends up in the page.
      config: { documentMode: 'string', enumsAsTypes: true, useTypeImports: true },
    },
  },
}

export default config
