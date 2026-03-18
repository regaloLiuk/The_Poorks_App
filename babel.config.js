module.exports = function (api) {
  api.cache(true);
  return {
    presets: [
      // jsxImportSource abilita NativeWind v5 come CSS engine nativo
      ['babel-preset-expo', { jsxImportSource: 'nativewind' }],
      'nativewind/babel',
    ],
  };
};
