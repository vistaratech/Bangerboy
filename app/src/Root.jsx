import { useCallback, useState } from 'react';
import { View } from 'react-native';
import { useAccount } from './account.js';
import App from './App.jsx';
import { Burst } from './Burst.jsx';
import { Login } from './Login.jsx';
import { calm } from './motion.js';
import { C } from './theme.js';

export default function Root() {
  const account = useAccount();
  const { enter } = account;
  // Set between a correct password and the app: where the burst starts, and who signed in.
  const [entering, setEntering] = useState(null);

  const finish = useCallback(() => {
    enter(entering.email);
    setEntering(null);
  }, [enter, entering]);

  if (account.email) return <App account={account} />;
  if (account.checking) return <View style={{ flex: 1, backgroundColor: C.paper }} />;
  return (
    <>
      <Login
        onSignIn={account.signIn}
        onSignedIn={(email, from) => (calm.matches ? enter(email) : setEntering({ email, from }))}
      />
      {entering && <Burst {...entering.from} onCovered={finish} />}
    </>
  );
}
