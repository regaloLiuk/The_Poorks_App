import { useColorScheme } from '@/components/useColorScheme';
import Colors from '@/constants/Colors';
import FontAwesome from '@expo/vector-icons/FontAwesome';
import { Tabs } from 'expo-router';

function TabBarIcon(props: {
  name: React.ComponentProps<typeof FontAwesome>['name'];
  color: string;
}) {
  return <FontAwesome size={24} style={{ marginBottom: -3 }} {...props} />;
}

export default function TabLayout() {
  const colorScheme = useColorScheme();

  return (
    <Tabs
      screenOptions={{
        tabBarActiveTintColor: Colors[(colorScheme === 'dark' ? 'dark' : 'light')].tint,
        tabBarStyle: {
          borderTopWidth: 0,
          elevation: 0,
          shadowOpacity: 0,
        },
        headerShown: false,
      }}
    >
      {/* 1. Home — Dashboard personale "I miei voti" */}
      <Tabs.Screen
        name="index"
        options={{
          title: 'I miei voti',
          tabBarIcon: ({ color }) => <TabBarIcon name="star" color={color} />,
        }}
      />

      {/* 2. Friends — Gestione gruppi tramite codice */}
      <Tabs.Screen
        name="friends"
        options={{
          title: 'Gruppi',
          tabBarIcon: ({ color }) => <TabBarIcon name="users" color={color} />,
        }}
      />

      {/* 3. Note Wall — Feed globale anonimizzato */}
      <Tabs.Screen
        name="notewall"
        options={{
          title: 'Note Wall',
          tabBarIcon: ({ color }) => <TabBarIcon name="list-alt" color={color} />,
        }}
      />
    </Tabs>
  );
}
