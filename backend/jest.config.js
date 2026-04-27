/** @type {import('jest').Config} */
module.exports = {
  preset: 'ts-jest',
  testEnvironment: 'node',
  rootDir: 'src',
  testMatch: ['**/__tests__/**/*.test.ts'],
  moduleFileExtensions: ['ts', 'js'],
  collectCoverageFrom: ['services/**/*.ts', 'models/**/*.ts'],
  coverageDirectory: '__tests__/coverage',
  clearMocks: true,
  resetModules: true,
};
