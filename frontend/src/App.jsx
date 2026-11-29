import React, { useEffect, useState } from 'react';
import { api } from './api';

export default function App() {
  const [user, setUser] = useState(() => {
    const saved = localStorage.getItem('vc_user');
    return saved ? JSON.parse(saved) : null;
  });
  const [tab, setTab] = useState('explore');
  const [packages, setPackages] = useState([]);
  const [recommendations, setRecommendations] = useState([]);
  const [bookings, setBookings] = useState([]);
  const [allBookings, setAllBookings] = useState([]);
  const [allPayments, setAllPayments] = useState([]);

  const [filters, setFilters] = useState({ query: '', category: '', maxPrice: '', minSeats: '' });
  const [recommendTravelers, setRecommendTravelers] = useState(2);
  const [notice, setNotice] = useState(null);

  const [authMode, setAuthMode] = useState(null); // 'login' | 'register'
  const [authForm, setAuthForm] = useState({ name: '', email: '', password: '' });

  const [selectedPkg, setSelectedPkg] = useState(null);
  const [bookForm, setBookForm] = useState({ numberOfTravelers: 2, promoCode: '' });

  const [reviewPkg, setReviewPkg] = useState(null);
  const [reviews, setReviews] = useState([]);
  const [reviewForm, setReviewForm] = useState({ rating: 5, comment: '' });

  const [newPkg, setNewPkg] = useState({
    name: '', description: '', category: 'BEACH', durationDays: 4, price: 18000, availableSeats: 15, city: '', country: 'India'
  });

  const flash = (type, text) => {
    setNotice({ type, text });
    setTimeout(() => setNotice(null), 5000);
  };

  const loadPackages = async (activeFilters = filters) => {
    try {
      const data = await api.searchPackages(activeFilters);
      setPackages(data);
    } catch (e) {
      flash('error', e.message);
    }
  };

  const loadRecommendations = async () => {
    try {
      const matches = await api.recommendPackages({
        query: filters.query,
        category: filters.category,
        maxPrice: filters.maxPrice,
        travelers: recommendTravelers
      });
      setRecommendations(matches);
      flash('success', matches.length ? 'Trips matched to your preferences' : 'No trips match those preferences yet');
    } catch (e) {
      flash('error', e.message);
    }
  };

  const loadMyBookings = async () => {
    if (!user) return;
    try {
      setBookings(await api.getMyBookings());
    } catch (e) {
      flash('error', e.message);
    }
  };

  const loadAdminData = async () => {
    if (!user || user.role !== 'ADMIN') return;
    try {
      const [b, p] = await Promise.all([api.getAllBookings(), api.getAllPayments()]);
      setAllBookings(b);
      setAllPayments(p);
    } catch (e) {
      flash('error', e.message);
    }
  };

  useEffect(() => {
    loadPackages();
  }, []);

  useEffect(() => {
    if (tab === 'bookings') loadMyBookings();
    if (tab === 'admin') loadAdminData();
  }, [tab, user]);

  const handleAuth = async (e) => {
    e.preventDefault();
    try {
      const res = authMode === 'register'
        ? await api.register(authForm)
        : await api.login({ email: authForm.email, password: authForm.password });
      const u = { userId: res.userId, name: res.name, email: res.email, role: res.role };
      localStorage.setItem('vc_token', res.token);
      localStorage.setItem('vc_user', JSON.stringify(u));
      setUser(u);
      setAuthMode(null);
      flash('success', `${res.message} (${res.role})`);
    } catch (err) {
      flash('error', err.message);
    }
  };

  const logout = () => {
    localStorage.removeItem('vc_token');
    localStorage.removeItem('vc_user');
    setUser(null);
    setTab('explore');
  };

  const computePreview = () => {
    if (!selectedPkg) return { base: 0, discount: 0, finalAmount: 0 };
    const travelers = Math.max(1, Number(bookForm.numberOfTravelers) || 1);
    const base = selectedPkg.price * travelers;
    let rate = travelers >= 4 ? 0.10 : 0;
    const code = bookForm.promoCode.trim().toUpperCase();
    if (code === 'VOYAGE10') rate += 0.10;
    if (code === 'SUMMER20') rate += 0.20;
    const discount = Math.round(base * Math.min(rate, 0.5) * 100) / 100;
    return { base, discount, finalAmount: Math.max(1, base - discount) };
  };

  const handleCreateBooking = async (e) => {
    e.preventDefault();
    if (!user) {
      setAuthMode('login');
      return;
    }
    const { base } = computePreview();
    try {
      const created = await api.createBooking({
        userId: user.userId || 1,
        packageId: selectedPkg.id,
        numberOfTravelers: Number(bookForm.numberOfTravelers),
        totalAmount: base,
        promoCode: bookForm.promoCode.trim() || null
      });
      setSelectedPkg(null);
      flash('success', `Booking #${created.id} ${created.bookingStatus} — TXN: ${created.transactionId}`);
      loadPackages();
      setTab('bookings');
    } catch (err) {
      flash('error', err.message);
    }
  };

  const handleCancelBooking = async (id) => {
    try {
      const updated = await api.cancelBooking(id);
      flash('success', `Booking #${updated.id} ${updated.bookingStatus} (payment refunded & seats restored)`);
      loadMyBookings();
      loadPackages();
    } catch (err) {
      flash('error', err.message);
    }
  };

  const openReviews = async (pkg) => {
    setReviewPkg(pkg);
    try {
      setReviews(await api.getReviews(pkg.id));
    } catch (err) {
      flash('error', err.message);
    }
  };

  const handleSubmitReview = async (e) => {
    e.preventDefault();
    try {
      await api.addReview(reviewPkg.id, {
        reviewerName: user?.name || 'Traveler',
        rating: Number(reviewForm.rating),
        comment: reviewForm.comment
      });
      setReviewForm({ rating: 5, comment: '' });
      setReviews(await api.getReviews(reviewPkg.id));
      loadPackages();
      flash('success', 'Review submitted!');
    } catch (err) {
      flash('error', err.message);
    }
  };

  const handleCreatePackage = async (e) => {
    e.preventDefault();
    try {
      await api.createPackage({
        name: newPkg.name,
        description: newPkg.description,
        category: newPkg.category,
        durationDays: Number(newPkg.durationDays),
        price: Number(newPkg.price),
        availableSeats: Number(newPkg.availableSeats),
        destinations: [{ city: newPkg.city || 'Goa', country: newPkg.country || 'India' }]
      });
      flash('success', 'Travel package created');
      setNewPkg({ name: '', description: '', category: 'BEACH', durationDays: 4, price: 18000, availableSeats: 15, city: '', country: 'India' });
      loadPackages();
    } catch (err) {
      flash('error', err.message);
    }
  };

  const handleDeletePackage = async (id) => {
    try {
      await api.deletePackage(id);
      flash('success', 'Package deleted');
      loadPackages();
    } catch (err) {
      flash('error', err.message);
    }
  };

  const preview = computePreview();

  return (
    <div>
      <nav className="navbar">
        <div className="brand">VoyageCraft</div>
        <div className="nav-links">
          <button className={tab === 'explore' ? '' : 'secondary'} onClick={() => setTab('explore')}>Explore Packages</button>
          {user && (
            <button className={tab === 'bookings' ? '' : 'secondary'} onClick={() => setTab('bookings')}>My Bookings</button>
          )}
          {user?.role === 'ADMIN' && (
            <button className={tab === 'admin' ? '' : 'secondary'} onClick={() => setTab('admin')}>Admin Console</button>
          )}
          {user ? (
            <>
              <span className="badge">{user.name} ({user.role})</span>
              <button className="secondary small" onClick={logout}>Logout</button>
            </>
          ) : (
            <>
              <button className="secondary" onClick={() => setAuthMode('login')}>Login</button>
              <button onClick={() => setAuthMode('register')}>Sign Up</button>
            </>
          )}
        </div>
      </nav>

      <main className="container">
        {notice && <div className={`alert ${notice.type}`}>{notice.text}</div>}

        {tab === 'explore' && (
          <>
            <form className="filters" onSubmit={(e) => { e.preventDefault(); loadPackages(); }}>
              <input
                placeholder="Search destination or keyword (e.g. Goa, Manali, Heritage)..."
                value={filters.query}
                onChange={(e) => setFilters({ ...filters, query: e.target.value })}
              />
              <select value={filters.category} onChange={(e) => setFilters({ ...filters, category: e.target.value })}>
                <option value="">All Categories</option>
                <option value="BEACH">Beach</option>
                <option value="ADVENTURE">Adventure</option>
                <option value="HERITAGE">Heritage</option>
                <option value="LUXURY">Luxury</option>
              </select>
              <input
                type="number"
                placeholder="Max Price (₹)"
                value={filters.maxPrice}
                onChange={(e) => setFilters({ ...filters, maxPrice: e.target.value })}
              />
              <input
                type="number"
                placeholder="Min Seats"
                value={filters.minSeats}
                onChange={(e) => setFilters({ ...filters, minSeats: e.target.value })}
              />
              <input
                type="number"
                min="1"
                aria-label="Travelers for recommendations"
                placeholder="Travelers"
                value={recommendTravelers}
                onChange={(e) => setRecommendTravelers(Math.max(1, Number(e.target.value) || 1))}
              />
              <button type="submit">Search</button>
              <button type="button" className="secondary" onClick={loadRecommendations}>Find my trip</button>
            </form>

            {recommendations.length > 0 && (
              <section className="stack" aria-label="Recommended trips">
                <div className="row">
                  <h2 style={{ margin: 0 }}>Picked for your trip</h2>
                  <button className="secondary small" onClick={() => setRecommendations([])}>Hide</button>
                </div>
                <div className="grid">
                  {recommendations.map(({ travelPackage: pkg, matchScore, reasons }) => (
                    <article key={`recommendation-${pkg.id}`} className="card stack">
                      <div className="row"><span className="badge">{matchScore}% match</span><span className="muted">★ {pkg.averageRating || 0}</span></div>
                      <h3 style={{ margin: 0 }}>{pkg.name}</h3>
                      <p className="muted" style={{ margin: 0 }}>{(pkg.destinations || []).map((d) => `${d.city}, ${d.country}`).join(' • ')}</p>
                      <ul className="muted" style={{ margin: 0, paddingLeft: '1.25rem' }}>{reasons.map((reason) => <li key={reason}>{reason}</li>)}</ul>
                      <div className="row"><strong>₹{pkg.price?.toLocaleString()} / traveler</strong><span className="muted">{pkg.availableSeats} seats left</span></div>
                      <button onClick={() => {
                        if (!user) { setAuthMode('login'); return; }
                        setSelectedPkg(pkg);
                        setBookForm({ numberOfTravelers: 2, promoCode: '' });
                      }}>Book this trip</button>
                    </article>
                  ))}
                </div>
              </section>
            )}

            <div className="grid">
              {packages.map((pkg) => (
                <div key={pkg.id} className="card stack">
                  <div className="row">
                    <span className="badge">{pkg.category || 'GENERAL'}</span>
                    <span className="muted">★ {pkg.averageRating || 0} ({pkg.reviewCount || 0})</span>
                  </div>
                  <h3 style={{ margin: 0 }}>{pkg.name}</h3>
                  <p className="muted" style={{ margin: 0 }}>{pkg.description}</p>
                  <div className="muted">
                    Destinations: {(pkg.destinations || []).map((d) => `${d.city}, ${d.country}`).join(' • ') || 'Multi-city'}
                  </div>
                  <div className="row">
                    <strong>₹{pkg.price?.toLocaleString()} / traveler</strong>
                    <span className="muted">{pkg.availableSeats} seats left</span>
                  </div>
                  <div className="row">
                    <button onClick={() => {
                      if (!user) { setAuthMode('login'); return; }
                      setSelectedPkg(pkg);
                      setBookForm({ numberOfTravelers: 2, promoCode: '' });
                    }}>
                      Book Now
                    </button>
                    <button className="secondary" onClick={() => openReviews(pkg)}>Reviews</button>
                  </div>
                </div>
              ))}
            </div>
          </>
        )}

        {tab === 'bookings' && (
          <div className="stack">
            <h2>My Reservations</h2>
            {bookings.length === 0 && <div className="card muted">No bookings yet. Explore packages to reserve your trip!</div>}
            {bookings.map((b) => (
              <div key={b.id} className="card row">
                <div className="stack" style={{ gap: '0.25rem' }}>
                  <div className="row" style={{ justifyContent: 'flex-start' }}>
                    <strong>Booking #{b.id}</strong>
                    <span className={`badge ${b.bookingStatus}`}>{b.bookingStatus}</span>
                    {b.transactionId && <span className="badge">{b.transactionId}</span>}
                  </div>
                  <span className="muted">
                    Package #{b.packageId} • {b.numberOfTravelers} travelers • Paid ₹{b.finalAmount?.toLocaleString()}
                    {b.discountAmount > 0 ? ` (Saved ₹${b.discountAmount.toLocaleString()})` : ''}
                  </span>
                </div>
                {b.bookingStatus === 'CONFIRMED' && (
                  <button className="danger small" onClick={() => handleCancelBooking(b.id)}>Cancel & Refund</button>
                )}
              </div>
            ))}
          </div>
        )}

        {tab === 'admin' && user?.role === 'ADMIN' && (
          <div className="stack">
            <h2>Admin Console (RBAC Protected)</h2>
            <form className="card stack" onSubmit={handleCreatePackage}>
              <h3 style={{ margin: 0 }}>Create Travel Package</h3>
              <div className="grid">
                <input required placeholder="Package Name" value={newPkg.name} onChange={(e) => setNewPkg({ ...newPkg, name: e.target.value })} />
                <select value={newPkg.category} onChange={(e) => setNewPkg({ ...newPkg, category: e.target.value })}>
                  <option value="BEACH">BEACH</option>
                  <option value="ADVENTURE">ADVENTURE</option>
                  <option value="HERITAGE">HERITAGE</option>
                  <option value="LUXURY">LUXURY</option>
                </select>
                <input required type="number" placeholder="Price" value={newPkg.price} onChange={(e) => setNewPkg({ ...newPkg, price: e.target.value })} />
                <input required type="number" placeholder="Available Seats" value={newPkg.availableSeats} onChange={(e) => setNewPkg({ ...newPkg, availableSeats: e.target.value })} />
                <input required placeholder="City" value={newPkg.city} onChange={(e) => setNewPkg({ ...newPkg, city: e.target.value })} />
                <input required placeholder="Country" value={newPkg.country} onChange={(e) => setNewPkg({ ...newPkg, country: e.target.value })} />
              </div>
              <textarea required placeholder="Description" value={newPkg.description} onChange={(e) => setNewPkg({ ...newPkg, description: e.target.value })} />
              <button type="submit">Publish Package</button>
            </form>

            <div className="card stack">
              <h3 style={{ margin: 0 }}>Manage Packages</h3>
              {packages.map((p) => (
                <div key={p.id} className="row">
                  <span>#{p.id} {p.name} ({p.availableSeats} seats)</span>
                  <button className="danger small" onClick={() => handleDeletePackage(p.id)}>Delete</button>
                </div>
              ))}
            </div>

            <div className="grid">
              <div className="card stack">
                <h3 style={{ margin: 0 }}>All Bookings ({allBookings.length})</h3>
                {allBookings.map((b) => (
                  <div key={b.id} className="row">
                    <span>#{b.id} {b.userEmail}</span>
                    <span className={`badge ${b.bookingStatus}`}>{b.bookingStatus}</span>
                  </div>
                ))}
              </div>
              <div className="card stack">
                <h3 style={{ margin: 0 }}>All Payments ({allPayments.length})</h3>
                {allPayments.map((p) => (
                  <div key={p.id} className="row">
                    <span>{p.transactionId} (₹{p.amount})</span>
                    <span className={`badge ${p.paymentStatus}`}>{p.paymentStatus}</span>
                  </div>
                ))}
              </div>
            </div>
          </div>
        )}
      </main>

      {authMode && (
        <div className="modal-backdrop" onClick={() => setAuthMode(null)}>
          <form className="modal stack" onClick={(e) => e.stopPropagation()} onSubmit={handleAuth}>
            <h3 style={{ margin: 0 }}>{authMode === 'register' ? 'Create Traveler Account' : 'Sign In to VoyageCraft'}</h3>
            {authMode === 'register' && (
              <input required placeholder="Full Name" value={authForm.name} onChange={(e) => setAuthForm({ ...authForm, name: e.target.value })} />
            )}
            <input required type="email" placeholder="Email" value={authForm.email} onChange={(e) => setAuthForm({ ...authForm, email: e.target.value })} />
            <input required type="password" placeholder="Password (min 6 chars)" value={authForm.password} onChange={(e) => setAuthForm({ ...authForm, password: e.target.value })} />
            <div className="row">
              <button type="submit">{authMode === 'register' ? 'Register' : 'Login'}</button>
              <button type="button" className="secondary" onClick={() => setAuthMode(null)}>Cancel</button>
            </div>
          </form>
        </div>
      )}

      {selectedPkg && (
        <div className="modal-backdrop" onClick={() => setSelectedPkg(null)}>
          <form className="modal stack" onClick={(e) => e.stopPropagation()} onSubmit={handleCreateBooking}>
            <h3 style={{ margin: 0 }}>Book: {selectedPkg.name}</h3>
            <label className="stack">
              <span className="muted">Travelers (4+ travelers automatically get 10% group discount)</span>
              <input type="number" min="1" max={selectedPkg.availableSeats} value={bookForm.numberOfTravelers}
                onChange={(e) => setBookForm({ ...bookForm, numberOfTravelers: e.target.value })} />
            </label>
            <label className="stack">
              <span className="muted">Promo Code (try VOYAGE10 or SUMMER20)</span>
              <input placeholder="Optional promo code" value={bookForm.promoCode}
                onChange={(e) => setBookForm({ ...bookForm, promoCode: e.target.value })} />
            </label>
            <div className="card stack" style={{ gap: '0.3rem' }}>
              <div className="row"><span className="muted">Base Total</span><span>₹{preview.base.toLocaleString()}</span></div>
              <div className="row"><span className="muted">Smart Discount</span><span>- ₹{preview.discount.toLocaleString()}</span></div>
              <div className="row"><strong>Final Payable</strong><strong>₹{preview.finalAmount.toLocaleString()}</strong></div>
            </div>
            <div className="row">
              <button type="submit">Confirm & Pay</button>
              <button type="button" className="secondary" onClick={() => setSelectedPkg(null)}>Cancel</button>
            </div>
          </form>
        </div>
      )}

      {reviewPkg && (
        <div className="modal-backdrop" onClick={() => setReviewPkg(null)}>
          <div className="modal stack" onClick={(e) => e.stopPropagation()}>
            <h3 style={{ margin: 0 }}>Reviews — {reviewPkg.name}</h3>
            <div className="stack" style={{ maxHeight: 220, overflowY: 'auto' }}>
              {reviews.length === 0 && <span className="muted">No reviews yet. Be the first!</span>}
              {reviews.map((r) => (
                <div key={r.id} className="card" style={{ padding: '0.75rem' }}>
                  <div className="row"><strong>{r.reviewerName}</strong><span>★ {r.rating}/5</span></div>
                  <p className="muted" style={{ margin: '0.25rem 0 0' }}>{r.comment}</p>
                </div>
              ))}
            </div>
            {user && (
              <form className="stack" onSubmit={handleSubmitReview}>
                <select value={reviewForm.rating} onChange={(e) => setReviewForm({ ...reviewForm, rating: e.target.value })}>
                  <option value="5">5 — Excellent</option>
                  <option value="4">4 — Very Good</option>
                  <option value="3">3 — Good</option>
                  <option value="2">2 — Fair</option>
                  <option value="1">1 — Poor</option>
                </select>
                <textarea required placeholder="Share your experience..." value={reviewForm.comment}
                  onChange={(e) => setReviewForm({ ...reviewForm, comment: e.target.value })} />
                <button type="submit">Post Review</button>
              </form>
            )}
            <button className="secondary" onClick={() => setReviewPkg(null)}>Close</button>
          </div>
        </div>
      )}
    </div>
  );
}

