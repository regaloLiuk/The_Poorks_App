import { MongoClient, ObjectId } from 'mongodb';

// Caching della connessione al DB vitale per le performance in ambienti serverless
let cachedClient: MongoClient | null = null;

async function connectToDatabase() {
  if (cachedClient) return cachedClient;
  const client = new MongoClient(process.env.MONGODB_URI!);
  await client.connect();
  cachedClient = client;
  return client;
}

export async function POST(request: Request) {
  try {
    const body = await request.json();
    const { subjectID, deviceID, isAnonymous, scores, note } = body;

    // 1. Validazioni (la stessa logica di sicurezza di prima)
    if (!subjectID || !deviceID || !scores) {
      return Response.json({ error: "Dati mancanti" }, { status: 400 });
    }

    const { cat1, cat2, hasBonus } = scores;
    if (cat1 < 0 || cat1 > 5 || cat2 < 0 || cat2 > 5) {
      return Response.json({ error: "Punteggi non validi" }, { status: 400 });
    }

    // 2. Connessione a MongoDB
    const client = await connectToDatabase();
    const db = client.db('privacy_vibe_db');
    const ratingsCollection = db.collection('ratings');

    // 3. Logica Privacy & Scoring
    const totalScore = cat1 + cat2 + (hasBonus ? 1 : 0);
    const author_id = isAnonymous ? "Anonymous" : deviceID;

    const newRating = {
      subjectID: new ObjectId(subjectID),
      originalDeviceID: deviceID,
      author_id,
      isAnonymous,
      scores: { cat1, cat2, hasBonus, total: totalScore },
      note: note?.trim() || "",
      createdAt: new Date()
    };

    // 4. Inserimento a DB
    const result = await ratingsCollection.insertOne(newRating);

    return Response.json({ success: true, insertedId: result.insertedId }, { status: 201 });

  } catch (error) {
    console.error("Errore API:", error);
    return Response.json({ error: "Internal Server Error" }, { status: 500 });
  }
}